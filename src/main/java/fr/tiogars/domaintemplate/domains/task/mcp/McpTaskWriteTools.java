package fr.tiogars.domaintemplate.domains.task.mcp;

import static fr.tiogars.domaintemplate.domains.task.mcp.McpTaskTools.requirePositiveId;

import java.util.stream.Collectors;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import fr.tiogars.domaintemplate.domains.task.mcp.McpTaskTools.TaskResult;
import fr.tiogars.domaintemplate.domains.task.models.CreateTaskRequest;
import fr.tiogars.domaintemplate.domains.task.models.UpdateTaskRequest;
import fr.tiogars.domaintemplate.domains.task.services.TaskCreateService;
import fr.tiogars.domaintemplate.domains.task.services.TaskDeleteService;
import fr.tiogars.domaintemplate.domains.task.services.TaskUpdateService;
import jakarta.validation.Validator;

@Component
@ConditionalOnProperty(prefix = "app.mcp", name = "task-write-enabled", havingValue = "true")
public class McpTaskWriteTools {

    private final TaskCreateService create;
    private final TaskUpdateService update;
    private final TaskDeleteService delete;
    private final Validator validator;

    McpTaskWriteTools(TaskCreateService create, TaskUpdateService update, TaskDeleteService delete, Validator validator) {
        this.create = create;
        this.update = update;
        this.delete = delete;
        this.validator = validator;
    }

    @McpTool(name = "create_task", description = "Create a task with a unique code and a label.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false, openWorldHint = false))
    public TaskResult createTask(@McpToolParam(description = "Task fields, including code and label") CreateTaskRequest task) {
        validate(task);
        return create.create(task).map(TaskResult::new)
                .orElseThrow(() -> new IllegalArgumentException("A task with this code already exists."));
    }

    @McpTool(name = "update_task", description = "Replace the mutable fields of a task. Omitted fields are reset or cleared.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true, openWorldHint = false))
    public TaskResult updateTask(@McpToolParam(description = "Positive task identifier") Long id,
            @McpToolParam(description = "Replacement task fields, including label but not code") UpdateTaskRequest task) {
        Long taskId = requirePositiveId(id);
        validate(task);
        return update.update(taskId, task).map(TaskResult::new)
                .orElseThrow(() -> new IllegalArgumentException("Task not found."));
    }

    @McpTool(name = "delete_task", description = "Archive a task without removing its database record.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true, openWorldHint = false))
    public DeletedTask deleteTask(@McpToolParam(description = "Positive task identifier") Long id) {
        Long taskId = requirePositiveId(id);
        if (!delete.delete(taskId)) {
            throw new IllegalArgumentException("Task not found.");
        }
        return new DeletedTask(taskId, true);
    }

    private void validate(Object task) {
        if (task == null) {
            throw new IllegalArgumentException("Task fields are required.");
        }
        var violations = validator.validate(task);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; "));
            throw new IllegalArgumentException(message);
        }
    }

    public record DeletedTask(Long id, boolean deleted) {
    }
}
