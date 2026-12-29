package judgels.core;

import static java.util.stream.Collectors.joining;

import com.fasterxml.jackson.databind.JsonMappingException.Reference;
import com.fasterxml.jackson.databind.exc.InvalidNullException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import judgels.core.api.JudgelsApiError;

@Provider
public class InvalidNullExceptionMapper implements ExceptionMapper<InvalidNullException> {
    @Override
    public Response toResponse(InvalidNullException exception) {
        String field = exception.getPath().stream()
                .map(Reference::getFieldName)
                .collect(joining("."));
        String message = "Field '" + field + "' cannot be null. "
                + "To keep its value, leave it out. To clear a text field, send an empty string.";

        return Response
                .status(Status.BAD_REQUEST)
                .entity(new JudgelsApiError(Status.BAD_REQUEST.getStatusCode(), message, null))
                .type(MediaType.APPLICATION_JSON)
                .build();
    }
}
