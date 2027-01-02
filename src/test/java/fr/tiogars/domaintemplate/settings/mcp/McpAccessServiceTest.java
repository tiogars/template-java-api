package fr.tiogars.domaintemplate.settings.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class McpAccessServiceTest {

    @Mock
    private McpAccessRepository repository;

    private McpAccessService service;
    private McpAccessEntity stored;

    @BeforeEach
    void setUp() {
        service = new McpAccessService(repository);
    }

    @Test
    void rotationReplacesTheStoredHashAndRevocationDisablesAccess() {
        int id = McpAccessEntity.SETTINGS_ID;
        when(repository.existsById(id)).thenAnswer(invocation -> stored != null);
        when(repository.findById(id)).thenAnswer(invocation -> Optional.ofNullable(stored));
        when(repository.save(any(McpAccessEntity.class))).thenAnswer(invocation -> stored = invocation.getArgument(0));
        doAnswer(invocation -> {
            stored = null;
            return null;
        }).when(repository).deleteById(id);

        assertThat(service.isActive()).isFalse();
        String first = service.rotate();
        assertThat(stored.tokenHash()).matches("[0-9a-f]{64}").doesNotContain(first);
        assertThat(service.isActive()).isTrue();
        assertThat(service.accepts(first)).isTrue();
        assertThat(service.accepts(first + " ")).isFalse();

        String second = service.rotate();
        assertThat(second).isNotEqualTo(first);
        assertThat(service.accepts(first)).isFalse();
        assertThat(service.accepts(second)).isTrue();

        service.revoke();
        assertThat(service.isActive()).isFalse();
        assertThat(service.accepts(second)).isFalse();
    }
}
