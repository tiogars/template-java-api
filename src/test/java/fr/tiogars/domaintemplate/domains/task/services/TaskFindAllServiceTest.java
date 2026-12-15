package fr.tiogars.domaintemplate.domains.task.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import fr.tiogars.domaintemplate.domains.task.entities.TaskEntity;
import fr.tiogars.domaintemplate.domains.task.models.Task;
import fr.tiogars.domaintemplate.domains.task.models.TaskPriority;
import fr.tiogars.domaintemplate.domains.task.models.TaskStatus;
import fr.tiogars.domaintemplate.domains.task.repositories.TaskRepository;

@ExtendWith(MockitoExtension.class)
public class TaskFindAllServiceTest {

    @Mock
    private TaskRepository repository;

    @Test
    public void findAll_returnsTemplatesInRepositoryOrder() {
        TaskEntity customer = new TaskEntity("CUSTOMER", "Customer", null);
        ReflectionTestUtils.setField(customer, "createdBy", "creator");
        ReflectionTestUtils.setField(customer, "lastModifiedBy", "editor");
        when(repository.findAllByOrderByCodeAsc()).thenReturn(List.of(
                customer,
                new TaskEntity("ORDER", "Order", null)));

        List<Task> templates = new TaskFindAllService(repository).findAll();

        assertEquals(List.of("CUSTOMER", "ORDER"), templates.stream().map(Task::code).toList());
        assertEquals("creator", templates.getFirst().createdBy());
        assertEquals("editor", templates.getFirst().lastModifiedBy());
    }

    @Test
    public void toRecord_mapsAllTaskFields() {
        TaskEntity entity = mock(TaskEntity.class);
        Instant created = Instant.parse("2025-01-01T00:00:00Z");
        Instant modified = Instant.parse("2025-01-02T00:00:00Z");
        LocalDate dueDate = LocalDate.of(2025, 2, 1);
        when(entity.getId()).thenReturn(42L);
        when(entity.getCode()).thenReturn("TASK");
        when(entity.getLabel()).thenReturn("Task");
        when(entity.getDescription()).thenReturn("Description");
        when(entity.getCreatedDate()).thenReturn(created);
        when(entity.getLastModifiedDate()).thenReturn(modified);
        when(entity.getCreatedBy()).thenReturn("creator");
        when(entity.getLastModifiedBy()).thenReturn("editor");
        when(entity.getStatus()).thenReturn(TaskStatus.IN_PROGRESS);
        when(entity.getPriority()).thenReturn(TaskPriority.HIGH);
        when(entity.getDueDate()).thenReturn(dueDate);
        when(entity.getAssignedTo()).thenReturn("assignee");
        when(entity.getTagIds()).thenReturn(List.of(1L, 2L));
        when(entity.getNomenclatureId()).thenReturn(3L);

        assertEquals(new Task(42L, "TASK", "Task", "Description", created, modified, "creator", "editor",
                TaskStatus.IN_PROGRESS, TaskPriority.HIGH, dueDate, "assignee", List.of(1L, 2L), 3L),
                TaskFindAllService.toRecord(entity));
    }
}
