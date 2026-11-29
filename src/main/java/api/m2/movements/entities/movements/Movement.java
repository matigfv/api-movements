package api.m2.movements.entities.movements;

import api.m2.movements.entities.WorkspaceScoped;

import api.m2.movements.entities.commons.Bank;
import api.m2.movements.entities.commons.Category;
import api.m2.movements.entities.commons.Currency;
import api.m2.movements.enums.MovementType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "movements", indexes = {
        @Index(name = "idx_movement_date", columnList = "date"),
        @Index(name = "idx_movement_workspace_date", columnList = "workspace_id, date"),
        @Index(name = "idx_movement_user_date", columnList = "user_id, date")
})
@Getter
@Setter
@ToString(exclude = {"categories", "currency", "bank"})
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Movement implements WorkspaceScoped {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 60)
    private String description;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "movement_categories",
            joinColumns = @JoinColumn(name = "movement_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id")
    )
    @Builder.Default
    private Set<Category> categories = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "currency_id")
    private Currency currency;

    @Column(name = "user_id")
    private Long ownerId;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bank_id")
    private Bank bank;

    @Column
    private Integer cuotaActual;
    @Column
    private Integer cuotasTotales;

    // Solo aplica a CREDITO: fecha de la última cuota del plan. Se calcula una única vez, al
    // crear la primera cuota (fecha de esa cuota + cuotasTotales - cuotaActual meses) — el cron
    // que genera cada cuota siguiente (ver CreditInstallmentJob) lo copia tal cual de la cuota
    // anterior, nunca lo recalcula.
    @Column(name = "last_credit_payment")
    private LocalDate lastCreditPayment;

    @Enumerated(EnumType.STRING)
    private MovementType type;

    @Column(nullable = false)
    private LocalDate date;
    @CreationTimestamp
    private LocalDateTime createdAt;
    @UpdateTimestamp
    private LocalDateTime updatedAt;

    @Column(name = "exchange_rate", precision = 15, scale = 6)
    private BigDecimal exchangeRate;

    // Clave de idempotencia del alta (ver MovementToAdd.clientId). Null para movimientos que no
    // vienen de un cliente con cola offline; único por workspace cuando está presente.
    @Column(name = "client_id", length = 36)
    private String clientId;
}
