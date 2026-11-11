package com.planogram.planogrambackend.common.paging;

import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Getter @Setter
public class PageQuery {
    private int page = 0;
    private int size = 20;
    private String search = "";
    private String sort = "newest";

    public void validate() {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 100");
        if (sort == null || !java.util.Set.of("newest", "oldest", "name", "name-desc").contains(sort))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort order");
        if (search == null) search = "";
        search = search.strip();
        if (search.length() > 200)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search must not exceed 200 characters");
    }

    /** Field names come from the owning module, never from request parameters. */
    public Pageable toPageable(String idProperty, String nameProperty) {
        validate();
        String property = sort.startsWith("name") ? nameProperty : "createdAt";
        Sort.Direction direction = sort.equals("oldest") || sort.equals("name")
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(page, size, Sort.by(direction, property).and(Sort.by(idProperty)));
    }
}
