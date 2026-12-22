package com.e.commerce.exception;

/**
 * O usuário já atingiu o número de pedidos não pagos com reserva ativa.
 */
public class OrderLimitExceededException extends RuntimeException {

    public OrderLimitExceededException(String message) {
        super(message);
    }
}
