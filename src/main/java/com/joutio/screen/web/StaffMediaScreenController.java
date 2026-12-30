package com.joutio.screen.web;

import com.joutio.media.valueobject.MediaOrigin;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.StaffMediaScreenService;
import com.joutio.screen.view.StaffMediaItem;
import com.joutio.screen.view.StaffMediaScreen;
import com.joutio.screen.view.StaffMediaSort;
import com.joutio.screen.view.StaffMediaUsage;
import com.joutio.screen.view.StaffMediaUse;
import com.joutio.shared.valueobject.SearchResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Modération › Médias, dans les apps. */
@RestController
@RequestMapping("/api/admin/screens/media")
@RequiredArgsConstructor
class StaffMediaScreenController {

    private final StaffMediaScreenService screens;

    @GetMapping("/objects")
    StaffMediaScreen staffMedia(@RequestAttribute PlayerIdentifier me,
                                @RequestParam(required = false) @Nullable @Size(max = 100) String q,
                                @RequestParam(required = false) @Nullable MediaOrigin origin,
                                @RequestParam(defaultValue = "") Set<StaffMediaUse> uses,
                                @RequestParam(defaultValue = "false") boolean unused,
                                @RequestParam(defaultValue = "RECENT") StaffMediaSort sort,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.media(me, q, origin, uses, unused, sort, page, size);
    }

    @GetMapping("/object")
    StaffMediaItem staffMediaObject(@RequestAttribute PlayerIdentifier me, @RequestParam String key) {
        return screens.object(me, key);
    }

    @GetMapping("/usage")
    SearchResponse<StaffMediaUsage> staffMediaUsage(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                    @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.usage(page, size);
    }
}
