package com.redpatrimonial.ms_rutas.util;

/**
 * Distancias y tiempos a pie entre recintos.
 * Usa los mismos valores que la app (CalculadoraTiempos.kt) para que los números coincidan:
 * Haversine, +30% porque las calles no van en línea recta, y 4,5 km/h caminando.
 */
public final class Distancia {

    private static final double RADIO_TIERRA_KM = 6371.0;
    public static final double FACTOR_CALLES = 1.3;
    public static final double VELOCIDAD_A_PIE_KMH = 4.5;

    private Distancia() {
    }

    /** Distancia en línea recta entre dos coordenadas GPS (fórmula de Haversine). */
    public static double kilometros(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return RADIO_TIERRA_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** Distancia caminando por calles (línea recta × 1,3). */
    public static double kilometrosCaminando(double lat1, double lng1, double lat2, double lng2) {
        return kilometros(lat1, lng1, lat2, lng2) * FACTOR_CALLES;
    }

    /** Minutos caminando a 4,5 km/h, redondeados al entero más cercano. */
    public static int minutosCaminando(double km) {
        return (int) Math.round(km / VELOCIDAD_A_PIE_KMH * 60);
    }
}
