package com.redpatrimonial.ms_rutas.exceptions;

// Otro microservicio del que dependemos (ms-recintos) no respondió: se informa con 503
public class ServicioNoDisponibleException extends RuntimeException {
    public ServicioNoDisponibleException(String mensaje) {
        super(mensaje);
    }
}
