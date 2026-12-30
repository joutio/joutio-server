package com.joutio.media.web;

import com.joutio.media.service.MediaInventoryService;
import com.joutio.media.valueobject.AdminMediaDeleteResult;
import com.joutio.media.valueobject.AdminMediaPurge;
import com.joutio.media.valueobject.AdminMediaStats;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class AdminMediaController {

    private final MediaInventoryService inventory;

    @GetMapping("/api/admin/media/stats")
    AdminMediaStats stats() {
        return inventory.stats();
    }

    @DeleteMapping("/api/admin/media/objects")
    AdminMediaDeleteResult deleteObject(@RequestParam String key, @RequestParam(defaultValue = "false") boolean force) {
        return inventory.deleteObject(key, force);
    }

    @PostMapping("/api/admin/media/purge-orphans")
    AdminMediaPurge purgeOrphans() {
        return inventory.purgeOrphans();
    }
}
