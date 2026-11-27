package org.gradle.wrapper;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/**
 * Self-contained bootstrap compatible with the project's Gradle wrapper files.
 * The official wrapper binary could not be retrieved in the authoring runtime;
 * this transparent Java implementation downloads Gradle 8.13 and verifies its
 * independently published SHA-256 before executing it. It is NOT Gradle's
 * official wrapper implementation. Its source ships next to its JAR.
 */
public final class GradleWrapperMain {
    public static void main(String[] args) throws Exception {
        Path project = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        Path props = project.resolve("gradle/wrapper/gradle-wrapper.properties");
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(props)) { p.load(in); }
        String distribution = Objects.requireNonNull(p.getProperty("distributionUrl"));
        String expectedHash = Objects.requireNonNull(p.getProperty("distributionSha256Sum"));
        String zipName = distribution.substring(distribution.lastIndexOf('/') + 1);
        if (!zipName.equals("gradle-8.13-bin.zip")) throw new IOException("Unexpected Gradle distribution");
        Path home = Paths.get(System.getenv().getOrDefault("GRADLE_USER_HOME",
            System.getProperty("user.home") + "/.gradle"));
        Path directory = home.resolve("wrapper/dists/laserfachadas-gradle-8.13");
        Path installed = directory.resolve("gradle-8.13");
        Path launcher = installed.resolve(isWindows() ? "bin/gradle.bat" : "bin/gradle");
        if (!Files.isRegularFile(launcher)) {
            Files.createDirectories(directory);
            Path zip = directory.resolve(zipName);
            if (!Files.isRegularFile(zip) || !checksum(zip).equalsIgnoreCase(expectedHash)) {
                Files.deleteIfExists(zip);
                Path partial = directory.resolve(zipName + ".partial");
                System.err.println("Downloading verified Gradle 8.13 distribution...");
                URI uri = URI.create(distribution);
                URLConnection conn = uri.toURL().openConnection();
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(120000);
                try (InputStream stream = conn.getInputStream()) {
                    Files.copy(stream, partial, StandardCopyOption.REPLACE_EXISTING);
                }
                if (!checksum(partial).equalsIgnoreCase(expectedHash)) {
                    Files.deleteIfExists(partial);
                    throw new SecurityException("Gradle archive failed SHA-256 verification");
                }
                Files.move(partial, zip, StandardCopyOption.REPLACE_EXISTING);
            }
            try (ZipInputStream entries = new ZipInputStream(Files.newInputStream(zip))) {
                ZipEntry entry;
                while ((entry = entries.getNextEntry()) != null) {
                    Path path = directory.resolve(entry.getName()).normalize();
                    if (!path.startsWith(directory)) throw new SecurityException("Unsafe ZIP path");
                    if (entry.isDirectory()) Files.createDirectories(path);
                    else {
                        Files.createDirectories(path.getParent());
                        Files.copy(entries, path, StandardCopyOption.REPLACE_EXISTING);
                    }
                    entries.closeEntry();
                }
            }
            if (!Files.isRegularFile(launcher)) throw new IOException("Gradle extraction failed");
            launcher.toFile().setExecutable(true);
        }
        List<String> command = new ArrayList<>();
        if (isWindows()) { command.add("cmd"); command.add("/c"); }
        command.add(launcher.toAbsolutePath().toString());
        Collections.addAll(command, args);
        Process process = new ProcessBuilder(command).directory(project.toFile()).inheritIO().start();
        System.exit(process.waitFor());
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private static String checksum(Path file) throws Exception {
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = new byte[65536];
            int length;
            while ((length = in.read(buf)) != -1) hash.update(buf, 0, length);
        }
        StringBuilder out = new StringBuilder();
        for (byte part : hash.digest()) out.append(String.format("%02x", part & 0xff));
        return out.toString();
    }
}
