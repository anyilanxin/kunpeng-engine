/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.connector.generator.gradle;

import com.anyilanxin.connector.generator.api.GeneratorConfiguration;
import com.anyilanxin.connector.generator.api.GeneratorConfiguration.ConnectorMode;
import com.anyilanxin.connector.generator.api.GeneratorConfiguration.GenerationFeature;
import com.anyilanxin.connector.generator.dsl.ElementTemplate;
import com.anyilanxin.connector.generator.java.ClassBasedTemplateGenerator;
import com.anyilanxin.connector.generator.java.json.ElementTemplateModule;
import com.anyilanxin.connector.generator.java.util.VersionedElementTemplate;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Command line runner for class-based element template generation, mirroring the core path of the
 * upstream element-template-generator maven-plugin mojo: it loads the connector class, runs {@link
 * ClassBasedTemplateGenerator} and writes the templates as JSON files. Invoked by the {@code
 * kunpeng.element-template} Gradle plugin via a JavaExec task; the connector classes and their
 * annotations are expected on the JVM class path (the task assembles it from the module's compile
 * class path and output).
 *
 * <p>Arguments:
 *
 * <ul>
 *   <li>{@code --output <dir>} — output directory (default {@code element-templates})
 *   <li>{@code --connector <fqcn>} — connector class, repeatable
 *   <li>{@code --file-name <templateId>=<fileName>} — template id to file name mapping, repeatable
 *   <li>{@code --feature <name>=<value>} — generation feature toggles, repeatable
 *   <li>{@code --hybrid} — also generate hybrid-mode templates into {@code hybrid/}
 *   <li>{@code --version-history} — snapshot the current template into the versioned directory when
 *       its version changes
 *   <li>{@code --versioned-dir <dir>} — versioned directory (default {@code <output>/versioned})
 * </ul>
 */
public class ElementTemplateGenerationMain {

  private static final ObjectMapper OBJECT_MAPPER =
      JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
  private static final ObjectWriter OBJECT_WRITER =
      JsonMapper.builder()
          .addModule(new ElementTemplateModule())
          .build()
          .writer()
          .with(
              new DefaultPrettyPrinter()
                  .withObjectIndenter(new DefaultIndenter().withLinefeed("\n")));
  private static final String HYBRID_TEMPLATES_DIR = "hybrid";

  public static void main(String[] args) throws Exception {
    String outputDirectory = "element-templates";
    String versionedDirectory = null;
    List<String> connectorClasses = new ArrayList<>();
    Map<String, String> fileNames = new HashMap<>();
    Map<String, Boolean> features = new HashMap<>();
    boolean hybrid = false;
    boolean versionHistory = false;

    for (int i = 0; i < args.length; i++) {
      switch (args[i]) {
        case "--output" -> outputDirectory = requireValue(args, ++i, args[i - 1]);
        case "--versioned-dir" -> versionedDirectory = requireValue(args, ++i, args[i - 1]);
        case "--connector" -> connectorClasses.add(requireValue(args, ++i, args[i - 1]));
        case "--file-name" -> {
          String mapping = requireValue(args, ++i, args[i - 1]);
          int separator = mapping.indexOf('=');
          if (separator <= 0 || separator == mapping.length() - 1) {
            throw new IllegalArgumentException(
                "Invalid --file-name mapping, expected <templateId>=<fileName>: " + mapping);
          }
          fileNames.put(mapping.substring(0, separator), mapping.substring(separator + 1));
        }
        case "--feature" -> {
          String mapping = requireValue(args, ++i, args[i - 1]);
          int separator = mapping.indexOf('=');
          if (separator <= 0 || separator == mapping.length() - 1) {
            throw new IllegalArgumentException(
                "Invalid --feature mapping, expected <name>=<value>: " + mapping);
          }
          features.put(
              mapping.substring(0, separator),
              Boolean.parseBoolean(mapping.substring(separator + 1)));
        }
        case "--hybrid" -> hybrid = true;
        case "--version-history" -> versionHistory = true;
        default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
      }
    }

    if (connectorClasses.isEmpty()) {
      throw new IllegalArgumentException("No connector classes specified (--connector)");
    }
    for (String fileName : fileNames.values()) {
      if (!fileName.endsWith(".json")) {
        throw new IllegalArgumentException("File name must end with .json, but was " + fileName);
      }
    }
    if (versionedDirectory == null) {
      versionedDirectory = outputDirectory + File.separator + "versioned";
    }

    Map<GenerationFeature, Boolean> generationFeatures =
        features.entrySet().stream()
            .collect(
                Collectors.toMap(
                    e -> {
                      try {
                        return GenerationFeature.valueOf(e.getKey());
                      } catch (IllegalArgumentException ex) {
                        throw new IllegalArgumentException(
                            "Unknown feature: "
                                + e.getKey()
                                + ". Known features are: "
                                + Arrays.toString(GenerationFeature.values()));
                      }
                    },
                    Map.Entry::getValue));

    var generator = new ClassBasedTemplateGenerator();
    List<VersionedElementTemplate> knownTemplates =
        versionHistory
            ? retrieveBasicElementTemplates(outputDirectory, versionedDirectory)
            : List.of();

    for (String connectorClass : connectorClasses) {
      System.out.println("Generating element template for " + connectorClass);
      Class<?> clazz = Class.forName(connectorClass);

      var configuration =
          new GeneratorConfiguration(
              ConnectorMode.NORMAL, null, null, null, null, generationFeatures);
      writeElementTemplates(
          generator.generate(clazz, configuration),
          false,
          fileNames,
          knownTemplates,
          outputDirectory,
          versionedDirectory,
          versionHistory);

      if (hybrid) {
        var hybridConfiguration =
            new GeneratorConfiguration(
                ConnectorMode.HYBRID, null, null, null, null, generationFeatures);
        writeElementTemplates(
            generator.generate(clazz, hybridConfiguration),
            true,
            fileNames,
            knownTemplates,
            outputDirectory,
            versionedDirectory,
            false);
      }
    }
  }

  private static String requireValue(String[] args, int index, String option) {
    if (index >= args.length) {
      throw new IllegalArgumentException("Missing value for argument " + option);
    }
    return args[index];
  }

  private static void writeElementTemplates(
      List<ElementTemplate> templates,
      boolean hybrid,
      Map<String, String> fileNames,
      List<VersionedElementTemplate> knownTemplates,
      String outputDirectory,
      String versionedDirectory,
      boolean versionHistory) {
    for (ElementTemplate template : templates) {
      String fileName = determineFileName(template, fileNames, hybrid);
      if (versionHistory && !hybrid) {
        manageElementTemplatesVersioning(
            template, knownTemplates, fileName, outputDirectory, versionedDirectory);
      }
      writeElementTemplate(template, hybrid, fileName, outputDirectory);
    }
  }

  private static void manageElementTemplatesVersioning(
      ElementTemplate template,
      List<VersionedElementTemplate> knownTemplates,
      String fileName,
      String outputDirectory,
      String versionedDirectory) {
    VersionedElementTemplate latestVersionedElementTemplate =
        new VersionedElementTemplate(template.id(), template.version());
    if (knownTemplates.stream().noneMatch(latestVersionedElementTemplate::equals)) {
      copyLatestBasicElementTemplate(fileName, outputDirectory, versionedDirectory);
    }
  }

  private static void copyLatestBasicElementTemplate(
      String fileName, String outputDirectory, String versionedDirectory) {
    File latestBasicElementTemplateFile = new File(outputDirectory, fileName);
    if (!latestBasicElementTemplateFile.exists()) {
      return;
    }
    try {
      VersionedElementTemplate latestVersionedElementTemplate =
          OBJECT_MAPPER.readValue(latestBasicElementTemplateFile, VersionedElementTemplate.class);

      Path versionedDir = Path.of(versionedDirectory);
      if (Files.notExists(versionedDir)) {
        Files.createDirectories(versionedDir);
      }
      Path destination =
          Path.of(
              versionedDirectory
                  + File.separator
                  + fileName.replaceFirst("\\.json$", "")
                  + "-"
                  + latestVersionedElementTemplate.version()
                  + ".json");
      if (Files.exists(destination)) {
        // Versioned snapshot already exists from a previous generation run — skip.
        return;
      }
      Files.copy(latestBasicElementTemplateFile.toPath(), destination);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private static List<VersionedElementTemplate> retrieveBasicElementTemplates(
      String outputDirectory, String versionedDirectory) {
    File latestTemplatesFolder = new File(outputDirectory);
    File versionedFolder = new File(versionedDirectory);
    Optional<File[]> listClassicFiles =
        Optional.ofNullable(
            latestTemplatesFolder.listFiles((dir, name) -> name.toLowerCase().endsWith(".json")));
    Optional<File[]> listVersionedFiles =
        Optional.ofNullable(
            versionedFolder.listFiles((dir, name) -> name.toLowerCase().endsWith(".json")));
    return Stream.concat(
            Arrays.stream(listClassicFiles.orElse(new File[0])),
            Arrays.stream(listVersionedFiles.orElse(new File[0])))
        .filter(File::isFile)
        .map(ElementTemplateGenerationMain::getBasicElementTemplate)
        .flatMap(Optional::stream)
        .toList();
  }

  private static Optional<VersionedElementTemplate> getBasicElementTemplate(File file) {
    try {
      return Optional.of(OBJECT_MAPPER.readValue(file, VersionedElementTemplate.class));
    } catch (JacksonException e) {
      // Skip templates that cannot be parsed (e.g., templates from other tools with incompatible
      // formats)
      System.out.println(
          "Skipping template file "
              + file.getName()
              + " as it cannot be parsed: "
              + e.getMessage());
      return Optional.empty();
    }
  }

  private static String determineFileName(
      ElementTemplate template, Map<String, String> fileNames, boolean hybrid) {
    String expectedId =
        hybrid && template.id() != null
            ? template.id().replace(GeneratorConfiguration.HYBRID_TEMPLATE_ID_SUFFIX, "")
            : template.id();
    String fileName =
        fileNames.getOrDefault(
            expectedId, transformConnectorNameToTemplateFileName(template.name()));
    if (hybrid) {
      fileName = fileName.replace(".json", "-hybrid.json");
    }
    return fileName;
  }

  private static void writeElementTemplate(
      ElementTemplate template, boolean hybrid, String fileName, String outputDirectory) {
    try {
      System.out.println("Writing element template to " + fileName);
      File file;
      if (hybrid) {
        file = new File(outputDirectory + File.separator + HYBRID_TEMPLATES_DIR, fileName);
      } else {
        file = new File(outputDirectory, fileName);
      }
      file.getParentFile().mkdirs();
      OBJECT_WRITER.writeValue(file, template);
    } catch (Exception e) {
      throw new RuntimeException("Failed to write element template", e);
    }
  }

  private static String transformConnectorNameToTemplateFileName(String connectorName) {
    // convert human-oriented name to kebab-case
    connectorName = connectorName.replaceAll(" ", "-");
    connectorName = connectorName.replaceAll("([a-z])([A-Z]+)", "$1-$2");
    connectorName = connectorName.replaceAll("[^a-zA-Z0-9-]", "");
    connectorName = connectorName.toLowerCase();
    return connectorName + ".json";
  }
}
