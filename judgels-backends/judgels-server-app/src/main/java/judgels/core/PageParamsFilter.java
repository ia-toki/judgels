package judgels.core;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.ext.Provider;
import java.util.List;
import java.util.Optional;

/** Rejects a page number or page size below 1, and a page size above 1000, for every endpoint with pages. */
@Provider
public class PageParamsFilter implements ContainerRequestFilter {
    private static final int MAX_PAGE_SIZE = 1000;

    @Override
    public void filter(ContainerRequestContext context) {
        for (String param : List.of("page", "pageSize")) {
            if (getValue(context, param).filter(value -> value < 1).isPresent()) {
                throw new BadRequestException("Query param '" + param + "' must be at least 1");
            }
        }
        if (getValue(context, "pageSize").filter(value -> value > MAX_PAGE_SIZE).isPresent()) {
            throw new BadRequestException("Query param 'pageSize' must be at most " + MAX_PAGE_SIZE);
        }
    }

    private static Optional<Integer> getValue(ContainerRequestContext context, String param) {
        String value = context.getUriInfo().getQueryParameters().getFirst(param);
        try {
            return Optional.ofNullable(value).map(Integer::valueOf);
        } catch (NumberFormatException e) {
            // A value that is not a number is rejected when the param is parsed.
            return Optional.empty();
        }
    }
}
