/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.acme.shipping;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackagedRulesIT {

    @Test
    void runsRulesFromBootInfWithoutPackageWarning(@TempDir Path directory) throws Exception {
        Path jar = Path.of(System.getProperty("example.jar"));
        try (JarFile archive = new JarFile(jar.toFile())) {
            assertNotNull(archive.getJarEntry("BOOT-INF/classes/org/acme/shipping/Shipping.drl"));
        }

        // The test classpath does not exercise Spring Boot's nested JAR layout.
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        Path log = directory.resolve("application.log");
        Process app = new ProcessBuilder(java.toString(), "-jar", jar.toString(), "50")
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        try {
            assertTrue(app.waitFor(60, TimeUnit.SECONDS), "Timed out running the example");
            String output = Files.readString(log);
            assertEquals(0, app.exitValue(), output);
            assertTrue(output.contains("Free shipping for order total 50"), output);
            assertFalse(output.lines().anyMatch(line -> line.contains("Shipping.drl") && line.contains("but declares package")), output);
        } finally {
            app.destroyForcibly();
        }
    }
}
