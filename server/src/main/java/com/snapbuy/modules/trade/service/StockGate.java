package com.snapbuy.modules.trade.service;

import com.snapbuy.core.Codes.*;

import java.util.function.IntSupplier;

public interface StockGate {
    enum Admission { DEBITED, UNAVAILABLE, BYPASS }
    Admission tryReserve(OrderKind type, String target, int quantity, IntSupplier available);
    void invalidate(OrderKind type, String target);
}
