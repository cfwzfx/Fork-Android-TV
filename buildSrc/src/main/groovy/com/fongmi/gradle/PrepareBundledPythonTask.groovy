package com.fongmi.gradle

import groovy.json.JsonOutput
import groovy.json.JsonSlurper

import org.apache.commons.compress.archivers.zip.ZipFile
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.security.DigestInputStream
import java.security.MessageDigest

abstract class PrepareBundledPythonTask extends DefaultTask {

    static final String VERSION = '1.1.4'
    private static final Map<String, String> APK_SHA256 = [
        'arm64-v8a': '86e8878a2099b786d8874acaad0fa611a6dfa30ad04cdcf51083c90edd6503dd',
        'armeabi-v7a': '3fdb2a2ebb52b30d8ffb1766ec49cb65f4c2e1416758af28d74d4c0c23fef20f'
    ].asImmutable()
    private static final String ASSETS = 'assets/chaquopy/'

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    abstract RegularFileProperty getArm64Apk()

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    abstract RegularFileProperty getArm32Apk()

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    abstract RegularFileProperty getAppArchive()

    @OutputDirectory
    abstract DirectoryProperty getJniDirectory()

    @OutputDirectory
    abstract DirectoryProperty getAssetsDirectory()

    @TaskAction
    void prepare() {
        File jni = jniDirectory.get().asFile
        File assets = assetsDirectory.dir('python-runtime').get().asFile
        byte[] helpers = appArchive.get().asFile.bytes
        stage(arm64Apk.get().asFile, AbiApkPackaging.ABI_FLAVORS.arm64, jni, assets, helpers)
        stage(arm32Apk.get().asFile, AbiApkPackaging.ABI_FLAVORS.arm32, jni, assets, helpers)
    }

    private static void stage(File archive, String abi, File jni, File assets, byte[] helpers) {
        def digest = MessageDigest.getInstance('SHA-256')
        archive.withInputStream { input ->
            new DigestInputStream(input, digest).transferTo(OutputStream.nullOutputStream())
        }
        if (digest.digest().encodeHex().toString() != APK_SHA256[abi]) throw new GradleException("Unexpected bundled Python APK hash for ${abi}")
        ZipFile.builder().setFile(archive).get().withCloseable { source ->
            def build = source.getInputStream(source.getEntry(ASSETS + 'build.json')).withCloseable { input ->
                new JsonSlurper().parse(input, 'UTF-8')
            }
            build.assets['app.imy'] = MessageDigest.getInstance('SHA-1').digest(helpers).encodeHex().toString()
            File nativeDirectory = new File(jni, abi)
            nativeDirectory.mkdirs()
            assets.mkdirs()
            stageSharedCpp(source, nativeDirectory, abi)
            for (String library : AbiApkPackaging.PYTHON_LIBRARIES) {
                def entry = source.getEntry("lib/${abi}/${library}")
                if (entry == null) throw new GradleException("Missing ${library} for ${abi}")
                new File(nativeDirectory, library).withOutputStream { output ->
                    source.getInputStream(entry).withCloseable { input -> input.transferTo(output) }
                }
            }
            new File(assets, "${abi}.apk").withOutputStream { output ->
                new ZipOutputStream(output).withCloseable { zip ->
                    source.entries.each { entry ->
                        if (!entry.directory && entry.name.startsWith(ASSETS)
                                && entry.name != ASSETS + 'app.imy' && entry.name != ASSETS + 'build.json') {
                            ZipEntry asset = new ZipEntry(entry.name)
                            asset.method = ZipEntry.STORED
                            asset.size = entry.size
                            asset.crc = entry.crc
                            asset.time = 0
                            zip.putNextEntry(asset)
                            source.getInputStream(entry).withCloseable { input -> input.transferTo(zip) }
                            zip.closeEntry()
                        }
                    }
                    writeAsset(zip, ASSETS + 'app.imy', helpers)
                    writeAsset(zip, ASSETS + 'build.json', JsonOutput.toJson(build).getBytes('UTF-8'))
                }
            }
        }
    }

    private static void stageSharedCpp(ZipFile source, File nativeDirectory, String abi) {
        for (String name : ['requirements-common.imy', "requirements-${abi}.imy".toString()]) {
            byte[] library = source.getInputStream(source.getEntry(ASSETS + name)).withCloseable { input ->
                new ZipInputStream(input).withCloseable { requirements ->
                    for (def entry = requirements.nextEntry; entry != null; entry = requirements.nextEntry) {
                        if (entry.name == 'chaquopy/lib/libc++_shared.so') return requirements.readAllBytes()
                    }
                    return null
                }
            }
            if (library != null) {
                MpvNativeLibraries.needed(library, abi)
                new File(nativeDirectory, 'libc++_shared.so').bytes = library
                return
            }
        }
        throw new GradleException("Bundled Python release lacks libc++_shared.so for ${abi}")
    }

    private static void writeAsset(ZipOutputStream zip, String path, byte[] bytes) {
        ZipEntry entry = new ZipEntry(path)
        entry.time = 0
        zip.putNextEntry(entry)
        zip.write(bytes)
        zip.closeEntry()
    }
}
