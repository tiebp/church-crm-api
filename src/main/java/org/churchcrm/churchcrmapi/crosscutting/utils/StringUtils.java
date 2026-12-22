package org.churchcrm.churchcrmapi.crosscutting.utils;

public class StringUtils {

    public static String normalize(String value){
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
