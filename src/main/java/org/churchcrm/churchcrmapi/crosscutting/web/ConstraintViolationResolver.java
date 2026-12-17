package org.churchcrm.churchcrmapi.crosscutting.web;

import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

/**
 * Maps a database constraint violation to an API exception for a specific DTO type.
 * Multiple resolvers may target the same DTO; the first match wins.
 */
public interface ConstraintViolationResolver<D> {

    Optional<RuntimeException> mapConstraintViolation(DataIntegrityViolationException ex, D dto);
}
