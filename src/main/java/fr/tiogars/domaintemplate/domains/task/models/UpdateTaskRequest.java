package fr.tiogars.domaintemplate.domains.task.models;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Defines the mutable business data of a Task. */
@Schema(description = "Mutable business data of a Task.")
public record UpdateTaskRequest(
        @Schema(example = "Customer", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String label,
        @Schema(example = "Updated customer Task", requiredMode = NOT_REQUIRED)
        String description,
        @Schema(requiredMode = NOT_REQUIRED)
        TaskStatus status,
        @Schema(requiredMode = NOT_REQUIRED)
        TaskPriority priority,
        @Schema(requiredMode = NOT_REQUIRED)
        LocalDate dueDate,
        @Schema(requiredMode = NOT_REQUIRED)
        String assignedTo,
        @Schema(requiredMode = NOT_REQUIRED)
        List<@NotNull @Positive Long> tagIds,
        @Schema(requiredMode = NOT_REQUIRED)
        @Positive Long nomenclatureId
) {
    public UpdateTaskRequest {
        status = status == null ? TaskStatus.TODO : status;
        priority = priority == null ? TaskPriority.NORMAL : priority;
        tagIds = tagIds == null ? List.of() : List.copyOf(tagIds);
    }

    public UpdateTaskRequest(String label, String description) {
        this(label, description, TaskStatus.TODO, TaskPriority.NORMAL, null, null, List.of(), null);
    }
}