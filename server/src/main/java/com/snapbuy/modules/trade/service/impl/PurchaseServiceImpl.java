package com.snapbuy.modules.trade.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.trade.service.PurchaseService;
import com.snapbuy.modules.trade.service.PurchaseTransaction;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;

@Service
public class PurchaseServiceImpl implements PurchaseService {
    private static final int LIMIT = 2048;
    private final Map<String, Deque<Order>> queues = new HashMap<>();
    private final CurrentUserService current;
    private final PurchaseTransaction transaction;
    private final TaskExecutor executor;

    public PurchaseServiceImpl(CurrentUserService current, PurchaseTransaction transaction,
                               @Qualifier("applicationTaskExecutor") TaskExecutor executor) {
        this.current = current;
        this.transaction = transaction;
        this.executor = executor;
    }

    @Override
    public Views.PurchaseView purchase(String productId, Requests.Purchase request) {
        try {
            return submitPurchase(productId, request).join();
        } catch (CompletionException ex) {
            if (ex.getCause() instanceof RuntimeException cause) throw cause;
            throw ex;
        }
    }

    @Override
    public CompletableFuture<Views.PurchaseView> submitPurchase(String productId, Requests.Purchase request) {
        return submit(current.currentId(), productId, request);
    }

    private CompletableFuture<Views.PurchaseView> submit(String buyerId, String productId, Requests.Purchase request) {
        if (request.requestId() == null || request.requestId().isBlank()) throw new BusinessException("缺少本次抢购编号");
        if (request.requestId().length() > 64) throw new BusinessException("抢购编号过长");
        Order order = new Order(buyerId, request, new CompletableFuture<>());
        synchronized (queues) {
            Deque<Order> queue = queues.get(productId);
            if (queue != null) {
                queue.addLast(order);
                return order.reply();
            }
            queue = new ArrayDeque<>();
            queue.add(order);
            queues.put(productId, queue);
            try {
                executor.execute(() -> drain(productId));
            } catch (RuntimeException failure) {
                queues.remove(productId);
                throw failure;
            }
        }
        return order.reply();
    }

    // 每件商品只有一个消费线程。取走当前队列后立即释放锁，不等凑批，不提前报成功。
    private void drain(String productId) {
        while (true) {
            List<Order> orders = new ArrayList<>();
            synchronized (queues) {
                Deque<Order> queue = queues.get(productId);
                if (queue.isEmpty()) {
                    queues.remove(productId);
                    return;
                }
                while (!queue.isEmpty() && orders.size() < LIMIT) orders.add(queue.removeFirst());
            }
            try {
                List<Result> results = execute(productId, orders);
                for (int i = 0; i < orders.size(); i++) {
                    Result result = results.get(i);
                    var reply = orders.get(i).reply();
                    if (result.error() == null) reply.complete(result.view());
                    else reply.completeExceptionally(result.error());
                }
            } catch (Throwable failure) {
                synchronized (queues) { orders.addAll(queues.remove(productId)); }
                for (Order order : orders) order.reply().completeExceptionally(failure);
                throw failure;
            }
        }
    }

    private List<Result> execute(String productId, List<Order> orders) {
        try {
            return transaction.purchase(productId, orders);
        } catch (DataAccessException | TransactionException failure) {
            // 已回滚的批次按原顺序拆分，隔离单条写入错误；重试仍先查成交编号。
            if (orders.size() == 1) return List.of(new Result(null, failure));
            int mid = orders.size() / 2;
            List<Result> results = new ArrayList<>(execute(productId, orders.subList(0, mid)));
            results.addAll(execute(productId, orders.subList(mid, orders.size())));
            return results;
        }
    }
}
