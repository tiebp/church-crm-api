package org.churchcrm.churchcrmapi.identity.internal.errors;

public class KeycloakUserCreationException extends RuntimeException {

    public KeycloakUserCreationException(int status) {
        super("Failed to create user in Keycloak. Status: " + status);
    }

    public KeycloakUserCreationException(Throwable cause) {
        super("Failed to create user in Keycloak", cause);
    }
}
