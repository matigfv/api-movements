package api.m2.movements.domain.keep;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "keep_connections")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class KeepConnection {
    @Id
    @Column(name = "workspace_id")
    private Long workspaceId;

    @Column(name = "api_key", nullable = false, length = 512)
    private String apiKey;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;
}
