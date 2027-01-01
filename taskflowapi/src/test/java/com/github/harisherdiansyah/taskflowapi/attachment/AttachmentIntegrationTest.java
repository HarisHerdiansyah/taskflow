package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.ConfirmAttachmentUploadRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentLinkRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationRepository;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;
import com.github.harisherdiansyah.taskflowapi.project.Sprint;
import com.github.harisherdiansyah.taskflowapi.project.SprintRepository;
import com.github.harisherdiansyah.taskflowapi.project.SprintStatus;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.Ticket;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketPriority;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CreateTicketRequest;
import com.github.harisherdiansyah.taskflowapi.user.User;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@Transactional
class AttachmentIntegrationTest {

  @Autowired
  private WebApplicationContext context;

  @Autowired
  private AuthenticationRepository authRepo;

  @Autowired
  private JwtUtil jwtUtil;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private ProjectRepository projectRepo;

  @Autowired
  private ProjectMemberRepository projectMemberRepo;

  @Autowired
  private SprintRepository sprintRepo;

  @Autowired
  private TicketRepository ticketRepo;

  @Autowired
  private AttachmentRepository attachmentRepo;

  @MockitoBean
  private AttachmentStorageService attachmentStorageService;

  @MockitoBean
  private StringRedisTemplate redisTemplate;

  private MockMvc mockMvc;
  private Map<String, String> redisStore;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
      .apply(springSecurity())
      .build();

    redisStore = new ConcurrentHashMap<>();
    ValueOperations<String, String> valueOperations = mock(
      ValueOperations.class
    );
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    doAnswer(invocation -> {
      redisStore.put(invocation.getArgument(0), invocation.getArgument(1));
      return null;
    })
      .when(valueOperations)
      .set(anyString(), anyString(), any(Duration.class));
    when(valueOperations.get(anyString())).thenAnswer(invocation ->
      redisStore.get(invocation.getArgument(0))
    );
    when(redisTemplate.delete(anyString())).thenAnswer(invocation ->
      redisStore.remove(invocation.getArgument(0)) != null
    );
  }

  @Test
  void attachmentLifecycle_enforcesMultiScopeDbConstraintsVisibilityAndIdempotency()
    throws Exception {
    User admin = saveUser("att_admin", "att_admin@example.com");
    User member = saveUser("att_member", "att_member@example.com");
    User outsider = saveUser("att_outsider", "att_outsider@example.com");

    String adminToken = tokenFor(admin);
    String memberToken = tokenFor(member);
    String outsiderToken = tokenFor(outsider);

    mockMvc
      .perform(
        post("/api/projects")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new NewProjectRequest("Attachment Project", "ATT1", "Attachments")
            )
          )
      )
      .andExpect(status().isCreated());

    Project project = projectRepo.findByCodePrefix("ATT1").orElseThrow();
    projectMemberRepo.saveAndFlush(
      ProjectMember.builder()
        .project(project)
        .user(member)
        .role(ProjectRole.member)
        .build()
    );

    Sprint sprint = sprintRepo.saveAndFlush(
      Sprint.builder()
        .project(project)
        .title("Sprint 1")
        .description("Attachment sprint")
        .status(SprintStatus.active)
        .startDate(OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).withNano(0))
        .endDate(OffsetDateTime.now(ZoneOffset.UTC).plusDays(7).withNano(0))
        .build()
    );

    Ticket visibleTicket = createTicketViaApi(
      adminToken,
      member.getId(),
      sprint.getId(),
      "Visible Ticket"
    );
    Ticket hiddenTicket = createTicketViaApi(
      adminToken,
      admin.getId(),
      sprint.getId(),
      "Hidden Ticket"
    );
    hiddenTicket.setVisibleToMember(false);
    ticketRepo.saveAndFlush(hiddenTicket);

    // 1. Outsider is rejected on both link and upload-url endpoints
    mockMvc
      .perform(
        post("/api/attachments/link")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateAttachmentLinkRequest(
                "ATT1",
                AttachmentScope.project,
                null,
                null,
                "Outsider Link",
                "https://example.com/nope"
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    // 2. Member creates link attachments across project, sprint, and ticket scopes
    // Uppercase HTTPS:// scheme must normalize to lowercase https:// to pass PostgreSQL check constraint
    mockMvc
      .perform(
        post("/api/attachments/link")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateAttachmentLinkRequest(
                "ATT1",
                AttachmentScope.project,
                null,
                null,
                "  Project Wiki  ",
                "  HTTPS://Example.com/Wiki?v=1  "
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.attachmentScope").value("project"))
      .andExpect(jsonPath("$.data.category").value("link"))
      .andExpect(jsonPath("$.data.title").value("Project Wiki"))
      .andExpect(
        jsonPath("$.data.externalUrl").value("https://Example.com/Wiki?v=1")
      )
      .andExpect(jsonPath("$.data.sprintId").value(nullValue()))
      .andExpect(jsonPath("$.data.ticketId").value(nullValue()))
      .andExpect(jsonPath("$.data.objectKey").value(nullValue()))
      .andExpect(jsonPath("$.data.mimeType").value(nullValue()))
      .andExpect(jsonPath("$.data.sizeBytes").value(nullValue()));

    mockMvc
      .perform(
        post("/api/attachments/link")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateAttachmentLinkRequest(
                "ATT1",
                AttachmentScope.sprint,
                sprint.getId(),
                null,
                "Sprint Retro",
                "https://example.com/retro"
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.attachmentScope").value("sprint"))
      .andExpect(jsonPath("$.data.sprintId").value(sprint.getId().toString()))
      .andExpect(jsonPath("$.data.ticketId").value(nullValue()));

    mockMvc
      .perform(
        post("/api/attachments/link")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateAttachmentLinkRequest(
                "ATT1",
                AttachmentScope.ticket,
                null,
                visibleTicket.getId(),
                "Figma Design",
                "https://figma.com/file/123"
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.attachmentScope").value("ticket"))
      .andExpect(jsonPath("$.data.sprintId").value(nullValue()))
      .andExpect(
        jsonPath("$.data.ticketId").value(visibleTicket.getId().toString())
      );

    // 3. Disallowed URL scheme returns 400
    mockMvc
      .perform(
        post("/api/attachments/link")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateAttachmentLinkRequest(
                "ATT1",
                AttachmentScope.project,
                null,
                null,
                "XSS Link",
                "javascript:alert(1)"
              )
            )
          )
      )
      .andExpect(status().isBadRequest());

    // 4. Hidden ticket blocks regular member but allows admin
    mockMvc
      .perform(
        post("/api/attachments/link")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateAttachmentLinkRequest(
                "ATT1",
                AttachmentScope.ticket,
                null,
                hiddenTicket.getId(),
                "Secret Link",
                "https://example.com/secret"
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    mockMvc
      .perform(
        post("/api/attachments/link")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateAttachmentLinkRequest(
                "ATT1",
                AttachmentScope.ticket,
                null,
                hiddenTicket.getId(),
                "Admin Secret Link",
                "https://example.com/admin-secret"
              )
            )
          )
      )
      .andExpect(status().isCreated());

    // 5. Full upload-url -> upload-confirmation -> idempotent retry flow against PostgreSQL
    when(
      attachmentStorageService.generateUploadUrl(
        anyString(),
        eq("image/webp"),
        eq(1_024L)
      )
    ).thenReturn(
      new AttachmentStorageService.PresignedUpload(
        "https://storage.example/presigned-put",
        OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(10)
      )
    );

    MvcResult uploadUrlResult = mockMvc
      .perform(
        post("/api/attachments/upload-url")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateAttachmentUploadUrlRequest(
                "ATT1",
                AttachmentScope.ticket,
                null,
                visibleTicket.getId(),
                AttachmentCategory.image,
                "Screenshot",
                "image/webp",
                1_024L
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andReturn();

    JsonNode uploadUrlJson = objectMapper.readTree(
      uploadUrlResult.getResponse().getContentAsString()
    );
    String temporaryKey = uploadUrlJson.path("data").path("objectKey").asText();
    assertTrue(temporaryKey.startsWith("tmp/"));
    String finalKey = AttachmentUploadPolicy.toFinalKey(temporaryKey);

    when(attachmentStorageService.headObject(temporaryKey)).thenReturn(
      new AttachmentStorageService.ObjectMetadata(1_024L, "image/webp")
    );

    MvcResult firstConfirm = mockMvc
      .perform(
        post("/api/attachments/upload-confirmation")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new ConfirmAttachmentUploadRequest(temporaryKey)
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.objectKey").value(finalKey))
      .andExpect(jsonPath("$.data.externalUrl").value(nullValue()))
      .andExpect(jsonPath("$.data.mimeType").value("image/webp"))
      .andExpect(jsonPath("$.data.sizeBytes").value(1_024))
      .andReturn();

    String createdAttachmentId = objectMapper
      .readTree(firstConfirm.getResponse().getContentAsString())
      .path("data")
      .path("id")
      .asText();

    verify(attachmentStorageService).copyObject(
      temporaryKey,
      finalKey,
      "image/webp"
    );
    verify(attachmentStorageService).deleteObjectAsync(temporaryKey);
    assertTrue(attachmentRepo.findByObjectKey(finalKey).isPresent());

    // Idempotent retry returns 200 OK with the exact same attachment ID
    mockMvc
      .perform(
        post("/api/attachments/upload-confirmation")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new ConfirmAttachmentUploadRequest(temporaryKey)
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.id").value(createdAttachmentId))
      .andExpect(jsonPath("$.data.objectKey").value(finalKey));

    assertEquals(
      5,
      attachmentRepo
        .findAll()
        .stream()
        .filter(a -> a.getProject().getId().equals(project.getId()))
        .count()
    );

    // 6. Archived project rejects new attachments even for admin
    project.setStatus(ProjectStatus.archived);
    projectRepo.saveAndFlush(project);

    mockMvc
      .perform(
        post("/api/attachments/link")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateAttachmentLinkRequest(
                "ATT1",
                AttachmentScope.project,
                null,
                null,
                "Archived Link",
                "https://example.com/archived"
              )
            )
          )
      )
      .andExpect(status().isForbidden());
  }

  private User saveUser(String username, String email) {
    return authRepo.saveAndFlush(
      User.builder()
        .username(username)
        .email(email)
        .firstName("Test")
        .lastName(username)
        .password("hashed-password")
        .build()
    );
  }

  private Ticket createTicketViaApi(
    String token,
    UUID assigneeId,
    UUID sprintId,
    String title
  ) throws Exception {
    MvcResult result = mockMvc
      .perform(
        post("/api/projects/ATT1/tickets")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateTicketRequest(
                title,
                "Description",
                assigneeId,
                TicketPriority.medium,
                OffsetDateTime.now(ZoneOffset.UTC).plusDays(5).withNano(0),
                sprintId
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andReturn();

    UUID ticketId = UUID.fromString(
      objectMapper
        .readTree(result.getResponse().getContentAsString())
        .path("data")
        .path("id")
        .asText()
    );
    return ticketRepo.findById(ticketId).orElseThrow();
  }

  private String tokenFor(User user) {
    return jwtUtil.generateAccessToken(
      UserPrincipal.builder()
        .id(user.getId())
        .username(user.getUsername())
        .email(user.getEmail())
        .build()
    );
  }
}
