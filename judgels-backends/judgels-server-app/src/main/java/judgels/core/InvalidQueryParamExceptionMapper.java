package judgels.core;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import judgels.core.api.JudgelsApiError;
import org.glassfish.jersey.server.ParamException.QueryParamException;

/** Turns a query param of the wrong type into a 400, because Jersey makes it a 404. */
@Provider
public class InvalidQueryParamExceptionMapper implements ExceptionMapper<QueryParamException> {
    @Override
    public Response toResponse(QueryParamException e) {
        String message = "Query param '" + e.getParameterName() + "' has an invalid value";
        return Response
                .status(Status.BAD_REQUEST)
                .entity(new JudgelsApiError(Status.BAD_REQUEST.getStatusCode(), message, null))
                .type(MediaType.APPLICATION_JSON)
                .build();
    }
}
