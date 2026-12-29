package com.snapbuy.core.persistence;

import com.snapbuy.core.security.SensitiveDataCipher;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.TypeHandler;
import org.springframework.stereotype.Component;

import java.sql.*;

// Only fields explicitly referencing this handler are encrypted.
@Component
public class SensitiveDataHandler implements TypeHandler<String> {
    private final SensitiveDataCipher cipher;

    public SensitiveDataHandler(SensitiveDataCipher cipher) { this.cipher = cipher; }

    @Override
    public void setParameter(PreparedStatement ps, int index, String value, JdbcType type) throws SQLException {
        ps.setString(index, value == null ? null : cipher.encrypt(value));
    }

    @Override
    public String getResult(ResultSet rs, String column) throws SQLException { return cipher.decrypt(rs.getString(column)); }
    @Override
    public String getResult(ResultSet rs, int index) throws SQLException { return cipher.decrypt(rs.getString(index)); }
    @Override
    public String getResult(CallableStatement cs, int index) throws SQLException { return cipher.decrypt(cs.getString(index)); }
}
