package fr.tiogars.domaintemplate.domains.task.mcp;

import java.util.List;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import fr.tiogars.domaintemplate.domains.task.models.Task;
import fr.tiogars.domaintemplate.domains.task.services.TaskFindAllService;
import fr.tiogars.domaintemplate.domains.task.services.TaskFindByIdService;

@Component
public class McpTaskTools {

    private final TaskFindAllService findAll;
    private final TaskFindByIdService findById;

    McpTaskTools(TaskFindAllService findAll, TaskFindByIdService findById) {
        this.findAll = findAll;
        this.findById = findById;
    }

    @McpTool(name = "list_tasks", description = "List tasks ordered by code.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public TaskList listTasks() {
        return new TaskList(findAll.findAll());
    }

    @McpTool(name = "get_task", description = "Get a task by its numeric identifier.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public TaskResult getTask(@McpToolParam(description = "Positive task identifier") Long id) {
        return findById.findById(requirePositiveId(id))
                .map(TaskResult::new)
                .orElseThrow(() -> new IllegalArgumentException("Task not found."));
    }

    static Long requirePositiveId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Task identifier must be positive.");
        }
        return id;
    }

    public record TaskList(List<Task> tasks) {
    }

    public record TaskResult(Task task) {
    }
}
