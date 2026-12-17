package com.hrms_backend.Controller;

import com.hrms_backend.DTO.EmployeeDocumentDto.Download;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

final class EmployeeFileResponses {

    private EmployeeFileResponses() {
    }

    static ResponseEntity<byte[]> file(Download download, boolean inline) {
        var disposition = inline ? ContentDisposition.inline() : ContentDisposition.attachment();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(download.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        disposition.filename(download.fileName(), StandardCharsets.UTF_8).build().toString())
                .contentLength(download.content().length)
                .body(download.content());
    }
}
