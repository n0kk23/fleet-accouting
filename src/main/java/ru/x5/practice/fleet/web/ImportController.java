package ru.x5.practice.fleet.web;

import java.io.IOException;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.x5.practice.fleet.importing.ImportResult;
import ru.x5.practice.fleet.importing.ImportService;
import ru.x5.practice.fleet.importing.error.ImportFileRequiredException;
import ru.x5.practice.fleet.web.dto.ImportTarget;

@RestController
public final class ImportController {

    private final ImportService service;

    public ImportController(ImportService service) {
        this.service = service;
    }

    @PostMapping("/import/{dataset}")
    public ImportResult upload(
            @PathVariable("dataset") ImportTarget target,
            @RequestPart(value = "file", required = false) @Nullable MultipartFile file
    ) throws IOException {
        if (file == null) {
            throw new ImportFileRequiredException("Upload the CSV in the file field");
        }

        return service.load(target.dataset(), file.getBytes());
    }
}
