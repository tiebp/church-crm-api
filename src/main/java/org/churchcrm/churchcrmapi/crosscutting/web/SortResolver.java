package org.churchcrm.churchcrmapi.crosscutting.web;

import org.springframework.data.domain.Sort;

import java.util.Map;
import java.util.function.Function;

/**
 * Defines the API sort fields supported by an entity search.
 */
public interface SortResolver {

    Map<String, Function<Sort.Direction, Sort>> sortFields();
}
