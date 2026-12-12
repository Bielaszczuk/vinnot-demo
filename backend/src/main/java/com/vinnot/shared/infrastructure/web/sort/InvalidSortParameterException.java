package com.vinnot.shared.infrastructure.web.sort;

import java.util.List;

/** A {@code sortBy} or {@code sortDirection} request parameter outside the values the list accepts. */
public class InvalidSortParameterException extends RuntimeException {

    private final String parameter;
    private final List<String> accepted;

    public InvalidSortParameterException(String parameter, List<String> accepted) {
        super("Unsupported " + parameter);
        this.parameter = parameter;
        this.accepted = List.copyOf(accepted);
    }

    public String getParameter() {
        return parameter;
    }

    public List<String> getAccepted() {
        return accepted;
    }
}
