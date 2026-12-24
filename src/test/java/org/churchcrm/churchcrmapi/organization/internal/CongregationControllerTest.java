package org.churchcrm.churchcrmapi.organization.internal;

import org.churchcrm.churchcrmapi.crosscutting.web.OrganizationId;
import org.churchcrm.churchcrmapi.organization.AddressDto;
import org.churchcrm.churchcrmapi.organization.CongregationDto;
import org.churchcrm.churchcrmapi.organization.CongregationSummaryDto;
import org.churchcrm.churchcrmapi.organization.PostCongregationDto;
import org.churchcrm.churchcrmapi.organization.internal.congregation.CongregationController;
import org.churchcrm.churchcrmapi.organization.internal.congregation.CongregationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CongregationControllerTest {

    @Mock
    private CongregationService service;

    @InjectMocks
    private CongregationController controller;

    @Test
    void createReturnsCreatedStatusLocationAndBody() {
        UUID churchId = UUID.randomUUID();
        UUID congregationId = UUID.randomUUID();
        var dto = new PostCongregationDto("North Campus", new AddressDto("123 Main Street", null, "Springfield", "62701"));
        var expected = new CongregationDto(
                congregationId,
                churchId,
                "North Campus",
                false,
                dto.address(),
                "admin",
                Instant.parse("2026-01-01T10:00:00Z"),
                "admin",
                Instant.parse("2026-01-01T10:00:00Z"));
        when(service.create(dto, churchId)).thenReturn(expected);

        ResponseEntity<CongregationDto> response = controller.create(dto, churchId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation()).hasToString("/churches/congregation/" + congregationId);
        assertThat(response.getBody()).isEqualTo(expected);
        verify(service).create(dto, churchId);
    }

    @Test
    void listReturnsSummariesForOrganization() {
        UUID churchId = UUID.randomUUID();
        var summaries = List.of(
                new CongregationSummaryDto(UUID.randomUUID(), churchId, "Zion", true, null),
                new CongregationSummaryDto(UUID.randomUUID(), churchId, "North Campus", false, null));
        when(service.list(churchId)).thenReturn(summaries);

        ResponseEntity<List<CongregationSummaryDto>> response = controller.list(churchId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(summaries);
        verify(service).list(churchId);
    }

    @Test
    void getReturnsCongregationForOrganization() {
        UUID churchId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        var expected = new CongregationDto(
                id,
                churchId,
                "North Campus",
                false,
                null,
                "admin",
                Instant.parse("2026-01-01T10:00:00Z"),
                "admin",
                Instant.parse("2026-01-01T10:00:00Z"));
        when(service.getById(id, churchId)).thenReturn(expected);

        ResponseEntity<CongregationDto> response = controller.get(id, churchId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(expected);
        verify(service).getById(id, churchId);
    }

    @Test
    void controllerMapsToCongregationsAndSecuresCreateAsAdmin() throws NoSuchMethodException {
        assertThat(CongregationController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/churches/congregation");

        Method create = CongregationController.class.getMethod(
                "create", PostCongregationDto.class, UUID.class);
        assertThat(create.getAnnotation(PreAuthorize.class).value()).isEqualTo("hasRole('ADMIN')");
        assertThat(create.getParameters()[1].isAnnotationPresent(OrganizationId.class)).isTrue();

        Method list = CongregationController.class.getMethod("list", UUID.class);
        assertThat(list.getAnnotation(PreAuthorize.class)).isNull();
        assertThat(list.getParameters()[0].isAnnotationPresent(OrganizationId.class)).isTrue();

        Method get = CongregationController.class.getMethod("get", UUID.class, UUID.class);
        assertThat(get.getAnnotation(PreAuthorize.class)).isNull();
        assertThat(get.getParameters()[1].isAnnotationPresent(OrganizationId.class)).isTrue();
    }
}
