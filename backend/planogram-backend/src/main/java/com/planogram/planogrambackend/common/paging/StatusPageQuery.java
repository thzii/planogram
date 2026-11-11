package com.planogram.planogrambackend.common.paging;

import lombok.Getter;
import lombok.Setter;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

/** Shared request syntax. Each module supplies its own allowed status values. */
@Getter
@Setter
public class StatusPageQuery extends PageQuery {
    private String status = "";

    public <E extends Enum<E>> E statusFilter(Class<E> type) {
        String value = status == null ? "" : status.strip().toUpperCase(Locale.ROOT);
        if (value.isEmpty() || value.equals("ALL")) return null;
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported status");
        }
    }

    public Boolean activeFilter() {
        ActiveStatus value = statusFilter(ActiveStatus.class);
        return value == null ? null : value == ActiveStatus.ACTIVE;
    }

    private enum ActiveStatus { ACTIVE, INACTIVE }
}
