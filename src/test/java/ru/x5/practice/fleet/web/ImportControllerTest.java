package ru.x5.practice.fleet.web;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.mock.web.MockMultipartHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;
import ru.x5.practice.fleet.dataset.DatasetRegistry;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.importing.ImportService;

public final class ImportControllerTest {

    @Test
    public void requiresAMultipartFile() throws Exception {
        var service = mock(ImportService.class);
        var mvc = mockMvc(service);

        mvc.perform(multipart("/import/vehicles"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("FILE_REQUIRED"));

        mvc.perform(post("/import/vehicles"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("FILE_REQUIRED"));

        mvc.perform(post("/import/unicorns"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("UNKNOWN_DATASET"));

        mvc.perform(post("/import/VEHICLES"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("UNKNOWN_DATASET"));

        verifyNoInteractions(service);
    }

    @Test
    public void returnsServerErrorWhenTheUploadedFileCannotBeRead() throws Exception {
        var service = mock(ImportService.class);
        var file = mock(MultipartFile.class);
        when(file.getName()).thenReturn("file");
        when(file.getBytes()).thenThrow(new IOException("Multipart temporary file is inaccessible"));

        var mvc = mockMvc(service);

        mvc.perform(multipart("/import/vehicles").with(request -> {
                    ((MockMultipartHttpServletRequest) request).addFile(file);
                    return request;
                }))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("FILE_READ_FAILED"))
                .andExpect(jsonPath("$.error.message").value("Could not read the uploaded CSV"));

        verifyNoInteractions(service);
    }

    private static MockMvc mockMvc(ImportService service) {
        var conversion = new DefaultFormattingConversionService();
        conversion.addConverter(new DatasetConverter(new DatasetRegistry(List.of(new VehicleValidator()))));

        return MockMvcBuilders.standaloneSetup(new ImportController(service))
                .setConversionService(conversion)
                .setControllerAdvice(new ImportExceptionHandler())
                .build();
    }
}
