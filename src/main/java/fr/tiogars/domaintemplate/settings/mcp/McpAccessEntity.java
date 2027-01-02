package fr.tiogars.domaintemplate.settings.mcp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "mcp_access")
public class McpAccessEntity {

    static final int SETTINGS_ID = 1;

    @Id
    private Integer id;

    @Column(nullable = false, length = 64)
    private String tokenHash;

    protected McpAccessEntity() {
    }

    McpAccessEntity(String tokenHash) {
        this.id = SETTINGS_ID;
        this.tokenHash = tokenHash;
    }

    String tokenHash() {
        return tokenHash;
    }
}
