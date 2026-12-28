package com.github.harisherdiansyah.taskflowapi.project;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import com.github.harisherdiansyah.taskflowapi.ticket.Ticket;
import com.github.harisherdiansyah.taskflowapi.user.User;
import com.github.harisherdiansyah.taskflowapi.workflow.TicketStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "id")
@ToString(exclude = {"creator", "members", "ticketStatuses", "sprints", "tickets"})
@Table(name = "projects")
public class Project {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false, length = 255)
  private String name;

  @Column(nullable = false, columnDefinition = "text")
  private String description;

  @Column(name = "code_prefix", unique = true, nullable = false, length = 20)
  private String codePrefix;

  @Builder.Default
  @Column(name = "ticket_counter", nullable = false)
  private int ticketCounter = 0;

  @Builder.Default
  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(nullable = false, columnDefinition = "project_status")
  private ProjectStatus status = ProjectStatus.on_going;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "creator_id", nullable = false)
  private User creator;

  @Builder.Default
  @OneToMany(mappedBy = "project")
  private List<ProjectMember> members = new ArrayList<>();

  @Builder.Default
  @OneToMany(mappedBy = "project")
  private List<TicketStatus> ticketStatuses = new ArrayList<>();

  @Builder.Default
  @OneToMany(mappedBy = "project")
  private List<Sprint> sprints = new ArrayList<>();

  @Builder.Default
  @OneToMany(mappedBy = "project")
  private List<Ticket> tickets = new ArrayList<>();

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  public boolean isArchived() {
    return this.status == ProjectStatus.archived;
  }

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;
}
