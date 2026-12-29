package com.snapbuy.core;

import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.snapbuy.common.BusinessException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.locks.LockSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public final class SnowflakeIds implements IdentifierGenerator, AutoCloseable {
    private static final long EPOCH = 1288834974657L;
    private static final int WINDOW = 1000;
    private final int node;
    private final FileChannel file;
    private final FileLock lock;
    private long last;
    private long ceiling;
    private int sequence;

    public SnowflakeIds(@Value("${snapbuy.id.datacenter}") int dc,
                        @Value("${snapbuy.id.worker}") int worker,
                        @Value("${snapbuy.id.directory}") String directory,
                        @Value("${spring.datasource.url}") String url) throws IOException {
        if (dc < 0 || dc > 31 || worker < 0 || worker > 31)
            throw new IllegalStateException("雪花节点编号必须在 0-31 之间");
        node = dc * 32 + worker;
        Path dir = Files.createDirectories(Path.of(directory));
        // 内存测试库互相隔离，不与持久库竞争同一个节点。
        String name = url.startsWith("jdbc:h2:mem:") ? "memory-" + Integer.toUnsignedString(url.hashCode()) : "node";
        file = FileChannel.open(dir.resolve(name + "-" + node + ".clock"),
                StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
        try {
            lock = file.tryLock();
            if (lock == null) throw new IllegalStateException("雪花节点已被占用");
            if (file.size() != 0) {
                ByteBuffer data = ByteBuffer.allocate(16);
                if (file.size() != 16 || file.read(data, 0) != 16)
                    throw new IllegalStateException("雪花节点时间记录不完整");
                data.flip();
                ceiling = data.getLong();
                if (ceiling < EPOCH || data.getLong() != ~ceiling)
                    throw new IllegalStateException("雪花节点时间记录异常");
                last = ceiling;
                sequence = 4095;
            }
        } catch (Exception failure) {
            file.close();
            throw failure;
        }
    }

    @Override
    public synchronized Long nextId(Object entity) {
        long now = System.currentTimeMillis();
        long deadline = System.nanoTime() + 2_000_000_000L;
        while (now < last || (now == last && sequence == 4095)) {
            if (System.nanoTime() - deadline >= 0 || Thread.currentThread().isInterrupted())
                throw new BusinessException("雪花节点时间异常，暂时无法发号");
            LockSupport.parkNanos(200_000L);
            now = System.currentTimeMillis();
        }
        if (now <= EPOCH || now - EPOCH >= (1L << 41) || !lock.isValid())
            throw new IllegalStateException("雪花节点不可用");
        if (now > ceiling) {
            long until = now + WINDOW;
            try {
                ByteBuffer data = ByteBuffer.allocate(16).putLong(until).putLong(~until).flip();
                while (data.hasRemaining()) file.write(data, data.position());
                file.force(true);
                ceiling = until;
            } catch (IOException failure) {
                throw new IllegalStateException("无法持久化雪花节点时间", failure);
            }
        }
        sequence = now == last ? sequence + 1 : 0;
        last = now;
        return ((now - EPOCH) << 22) | ((long) node << 12) | sequence;
    }

    @Override public synchronized void close() throws IOException { file.close(); }
}
