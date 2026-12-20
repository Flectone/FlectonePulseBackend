package net.flectone.pulse.backend.controller;

import net.flectone.pulse.backend.dto.AdminAddonDTO;
import net.flectone.pulse.backend.dto.AdminAddonRequest;
import net.flectone.pulse.backend.model.Addon;
import net.flectone.pulse.backend.repository.AddonsRepository;
import net.flectone.pulse.backend.service.AddonsService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AddonsAdminTest {

    @Test
    void createAndSoftDeleteAddonNormalizesFields() {
        AddonsRepository repo = mock(AddonsRepository.class);
        when(repo.save(any(Addon.class))).thenAnswer(inv -> {
            Addon a = inv.getArgument(0);
            if (a.getId() == null) {
                a.setId(42L);
            }
            return a;
        });

        AddonsService service = new AddonsService(repo);
        AdminAddonDTO created = service.createAddon(new AdminAddonRequest(
                "  TestAddon  ",
                "   ",
                "",
                " Описание на русском ",
                " English description ",
                " https://example.com ",
                null
        ));

        assertEquals(42L, created.id());
        assertEquals("TestAddon", created.name());
        assertNull(created.author());
        assertNull(created.avatarUrl());
        assertEquals("Описание на русском", created.descriptionRu());
        assertEquals("English description", created.descriptionEn());
        assertEquals("https://example.com", created.projectUrl());
        assertTrue(created.valid());

        Addon stored = new Addon();
        stored.setId(42L);
        stored.setName("TestAddon");
        stored.setDescriptionRu("Описание на русском");
        stored.setDescriptionEn("English description");
        stored.setValid(true);
        when(repo.findById(42L)).thenReturn(Optional.of(stored));

        AdminAddonDTO deleted = service.setAddonValid(42L, false);
        assertFalse(deleted.valid());

        AdminAddonDTO restored = service.setAddonValid(42L, true);
        assertTrue(restored.valid());
    }

    @Test
    void createAddonRejectsMissingRequiredFields() {
        AddonsService service = new AddonsService(mock(AddonsRepository.class));

        assertThrows(IllegalArgumentException.class, () -> service.createAddon(
                new AdminAddonRequest("", "Author", null, "ru", "en", null, true)
        ));
        assertThrows(IllegalArgumentException.class, () -> service.createAddon(
                new AdminAddonRequest("Name", "Author", null, "   ", "en", null, true)
        ));
        assertThrows(IllegalArgumentException.class, () -> service.createAddon(
                new AdminAddonRequest("Name", "Author", null, "ru", null, null, true)
        ));
    }

    @Test
    void publicQueryOnlyReadsValidAddons() {
        AddonsRepository repo = mock(AddonsRepository.class);
        when(repo.findAllByValidTrueOrderByIdAsc(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(repo.searchValid(eq("chat"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(repo.findRandomValid(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        AddonsService service = new AddonsService(repo);
        service.getAddons(0, 8, null, false);
        service.getAddons(0, 8, "chat", false);
        service.getAddons(0, 8, null, true);

        verify(repo).findAllByValidTrueOrderByIdAsc(any(Pageable.class));
        verify(repo).searchValid(eq("chat"), any(Pageable.class));
        verify(repo).findRandomValid(any(Pageable.class));
    }

    @Test
    void adminControllerEnforcesToken() {
        AddonsService service = mock(AddonsService.class);
        when(service.getAllAddonsForAdmin()).thenReturn(List.of());

        AdminAddonsController controller = new AdminAddonsController(service);

        controller.setAdminToken("");
        ResponseStatusException unconfigured = assertThrows(
                ResponseStatusException.class,
                () -> controller.listAddons("any")
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unconfigured.getStatusCode());

        controller.setAdminToken("super-secret");
        ResponseStatusException unauthorized = assertThrows(
                ResponseStatusException.class,
                () -> controller.listAddons("wrong")
        );
        assertEquals(HttpStatus.UNAUTHORIZED, unauthorized.getStatusCode());

        assertEquals(List.of(), controller.listAddons("super-secret"));
    }
}
