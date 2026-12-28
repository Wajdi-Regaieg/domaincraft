package com.domaincraft.application;

public class ModelNotFoundException extends RuntimeException {
    public ModelNotFoundException(String id) {
        super("No model with id " + id);
    }
}
