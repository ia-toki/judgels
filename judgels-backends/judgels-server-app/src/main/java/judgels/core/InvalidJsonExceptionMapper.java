package judgels.core;

import com.fasterxml.jackson.core.JsonGenerationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonMappingException.Reference;
import com.fasterxml.jackson.databind.exc.InvalidDefinitionException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.InvalidNullException;
import com.fasterxml.jackson.databind.exc.ValueInstantiationException;
import io.dropwizard.jersey.jackson.JsonProcessingExceptionMapper;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.ext.Provider;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import judgels.core.api.JudgelsApiError;
import judgels.core.api.PartialUpdateData;

/** Says which field of a JSON request body is wrong, and why. */
@Provider
public class InvalidJsonExceptionMapper extends JsonProcessingExceptionMapper {
    // The message of the exception that Immutables throws when a required attribute is missing.
    private static final Pattern MISSING_ATTRIBUTES_PATTERN =
            Pattern.compile("some of required attributes are not set \\[(.+)]");

    @Override
    public Response toResponse(JsonProcessingException e) {
        if (e instanceof JsonGenerationException || e instanceof InvalidDefinitionException) {
            // The server is at fault, not the request.
            return super.toResponse(e);
        }

        return Response
                .status(Status.BAD_REQUEST)
                .entity(new JudgelsApiError(Status.BAD_REQUEST.getStatusCode(), getMessage(e)))
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    private static String getMessage(JsonProcessingException e) {
        if (!(e instanceof JsonMappingException mappingException)) {
            return "Request body is not valid JSON";
        }

        String field = getField(mappingException);

        if (e instanceof InvalidNullException) {
            String message = "Field '" + field + "' cannot be null.";
            if (isInPartialUpdate(mappingException)) {
                message += " To keep its value, leave it out. To clear a text field, send an empty string.";
            }
            return message;
        }

        if (e instanceof ValueInstantiationException && e.getCause() instanceof IllegalStateException) {
            Matcher matcher = MISSING_ATTRIBUTES_PATTERN.matcher(String.valueOf(e.getCause().getMessage()));
            if (matcher.find()) {
                return (field.isEmpty() ? "Request body" : "Field '" + field + "'")
                        + " is missing required fields: " + matcher.group(1);
            }
        }

        String message = field.isEmpty()
                ? "Request body has an invalid value"
                : "Field '" + field + "' has an invalid value";
        if (e instanceof InvalidFormatException formatException) {
            message += ": '" + formatException.getValue() + "'";
            if (formatException.getTargetType().isEnum()) {
                message += ". Allowed: " + Arrays.toString(formatException.getTargetType().getEnumConstants());
            }
        }
        return message;
    }

    private static boolean isInPartialUpdate(JsonMappingException e) {
        List<Reference> path = e.getPath();
        return !path.isEmpty() && path.get(path.size() - 1).getFrom() instanceof PartialUpdateData;
    }

    /** Returns the path of the wrong field, e.g. {@code app.footer} or {@code [0].status}. */
    private static String getField(JsonMappingException e) {
        StringBuilder field = new StringBuilder();
        for (Reference reference : e.getPath()) {
            if (reference.getFieldName() == null) {
                field.append('[').append(reference.getIndex()).append(']');
            } else {
                field.append(field.isEmpty() ? "" : ".").append(reference.getFieldName());
            }
        }
        return field.toString();
    }
}
