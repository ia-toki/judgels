package judgels.core;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.ext.Provider;
import java.util.List;
import java.util.regex.Pattern;

/** Rejects a page number or page size below 1, for every endpoint with pages. */
@Provider
public class PageParamsFilter implements ContainerRequestFilter {
    private static final List<String> PARAMS = List.of("page", "pageSize");
    private static final Pattern BELOW_ONE_PATTERN = Pattern.compile("-\\d+|[+-]?0+");

    @Override
    public void filter(ContainerRequestContext context) {
        for (String param : PARAMS) {
            // A value that is not a number is rejected when the param is parsed.
            String value = context.getUriInfo().getQueryParameters().getFirst(param);
            if (value != null && BELOW_ONE_PATTERN.matcher(value).matches()) {
                throw new BadRequestException("Query param '" + param + "' must be at least 1");
            }
        }
    }
}
