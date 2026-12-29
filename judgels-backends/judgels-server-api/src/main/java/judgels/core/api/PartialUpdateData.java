package judgels.core.api;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A request body that changes only the fields it has. A field that is left out keeps its value, so a null, which would
 * otherwise read the same as a field left out, is rejected.
 */
@JsonInclude(JsonInclude.Include.NON_ABSENT)
public interface PartialUpdateData {}
