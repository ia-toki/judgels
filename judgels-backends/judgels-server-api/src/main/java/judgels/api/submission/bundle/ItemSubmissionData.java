package judgels.api.submission.bundle;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableItemSubmissionData.class)
public interface ItemSubmissionData {
    String getContainerJid();
    String getProblemAlias();
    String getItemJid();
    String getAnswer();

    class Builder extends ImmutableItemSubmissionData.Builder {}
}
