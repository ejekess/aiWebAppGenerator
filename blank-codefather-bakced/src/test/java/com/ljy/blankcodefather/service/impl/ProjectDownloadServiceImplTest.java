package com.ljy.blankcodefather.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectDownloadServiceImplTest {

    @Test
    void shouldZipProjectWithoutIgnoredFiles() throws IOException {
        ProjectDownloadServiceImpl downloadService = new ProjectDownloadServiceImpl();
        MockHttpServletResponse response = new MockHttpServletResponse();

        Path projectDir = Files.createTempDirectory("project-download-test");
        Files.createDirectories(projectDir.resolve("src"));
        Files.createDirectories(projectDir.resolve("node_modules/pkg"));
        Files.createDirectories(projectDir.resolve("dist"));
        Files.createDirectories(projectDir.resolve("logs"));

        Files.writeString(projectDir.resolve("src/main.js"), "console.log('hello');", StandardCharsets.UTF_8);
        Files.writeString(projectDir.resolve("README.md"), "# demo", StandardCharsets.UTF_8);
        Files.writeString(projectDir.resolve("node_modules/pkg/index.js"), "ignored", StandardCharsets.UTF_8);
        Files.writeString(projectDir.resolve("dist/index.html"), "ignored", StandardCharsets.UTF_8);
        Files.writeString(projectDir.resolve(".env"), "SECRET=1", StandardCharsets.UTF_8);
        Files.writeString(projectDir.resolve("logs/app.log"), "ignored", StandardCharsets.UTF_8);

        downloadService.downloadProjectAsZip(projectDir.toString(), "app-123-source", response);

        List<String> zipEntries = readZipEntries(response.getContentAsByteArray());

        assertTrue(zipEntries.stream().anyMatch(name -> name.endsWith("src/main.js")));
        assertTrue(zipEntries.stream().anyMatch(name -> name.endsWith("README.md")));
        assertFalse(zipEntries.stream().anyMatch(name -> name.contains("node_modules")));
        assertFalse(zipEntries.stream().anyMatch(name -> name.contains("dist")));
        assertFalse(zipEntries.stream().anyMatch(name -> name.endsWith(".env")));
        assertFalse(zipEntries.stream().anyMatch(name -> name.endsWith(".log")));
        assertTrue("application/zip".equals(response.getContentType()));
        assertTrue(response.getHeader("Content-Disposition").contains("attachment;"));
    }

    private List<String> readZipEntries(byte[] bytes) throws IOException {
        List<String> entryNames = new ArrayList<>();
        try (ZipInputStream zipInputStream = new ZipInputStream(new java.io.ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zipInputStream.getNextEntry()) != null) {
                entryNames.add(entry.getName());
            }
        }
        return entryNames;
    }
}
