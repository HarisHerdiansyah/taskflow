package com.github.harisherdiansyah.taskflowapi.common.event;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ProjectCreatedEvent(@NotNull UUID projectId) {

}
