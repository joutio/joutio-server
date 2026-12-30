package com.joutio.media.web;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.service.MediaService;
import com.joutio.media.valueobject.UploadedMedia;
import java.io.IOException;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
class MediaController {

    private final MediaService media;

    /** La partie absente arrive au service, qui refuse dans l'ordre : les droits, puis le fichier. */
    @PostMapping(path = "/api/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<UploadedMedia> upload(@RequestAttribute("me") AccountIdentifier me,
                                         @RequestPart("file") @Nullable MultipartFile file,
                                         @RequestParam(required = false) Boolean rightsDeclared,
                                         @RequestParam(required = false) String termsVersion,
                                         @RequestParam(required = false) String sourceNote) throws IOException {
        byte[] content = file == null ? null : file.getBytes();
        UploadedMedia uploaded = media.upload(me, content, Boolean.TRUE.equals(rightsDeclared), termsVersion, sourceNote);
        return ResponseEntity.created(URI.create(uploaded.url())).body(uploaded);
    }
}
