package com.e.commerce.exception;

/**
 * Quantidade de reposição ausente, não positiva ou acima do limite do estoque.
 */
public class InvalidStockQuantityException extends RuntimeException {

    public InvalidStockQuantityException(String message) {
        super(message);
    }
}
