package org.openreader.feature.updater

import android.content.Context
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLProtocol
import io.ktor.http.contentLength
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

class GitHubUpdateRepository(context: Context) {
    private val client = HttpClient(OkHttp)
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    private val updatesDirectory = File(context.applicationContext.cacheDir, "updates")

    suspend fun latestRelease(): ReleaseInfo? = withContext(ioDispatcher) {
        val response = client.get(RELEASES_URL) {
            accept(ContentType.Application.Json)
            header("User-Agent", "OpenReader-Android")
            header("X-GitHub-Api-Version", "2022-11-28")
        }
        if (response.status == HttpStatusCode.NotFound) return@withContext null
        if (response.status != HttpStatusCode.OK) error("No se pudo consultar GitHub")
        parseRelease(response.bodyAsText())
    }

    suspend fun download(
        release: ReleaseInfo,
        onProgress: (Int) -> Unit
    ): File = withContext(ioDispatcher) {
        val expectedSha = UpdatePolicy.normalizeSha256(release.expectedSha256)
            ?: error("La release no publica un hash SHA-256 válido")
        require(UpdatePolicy.isAllowedDownload(release.downloadUrl)) { "Origen de descarga inválido" }
        require(release.sizeBytes in 1..MAX_APK_BYTES) { "Tamaño de actualización inválido" }
        updatesDirectory.mkdirs()
        val destination = File(updatesDirectory, "openreader-${release.version}.apk")
        val temp = File(updatesDirectory, "${destination.name}.part")
        try {
            client.prepareGet(release.downloadUrl).execute { response ->
                if (response.status != HttpStatusCode.OK) error("No se pudo descargar la actualización")
                if (response.call.request.url.protocol != URLProtocol.HTTPS) {
                    error("La descarga abandonó una conexión segura")
                }
                val total = response.contentLength() ?: release.sizeBytes
                if (total != release.sizeBytes) error("El tamaño anunciado no coincide")
                response.bodyAsChannel().toInputStream().use { input ->
                    temp.outputStream().buffered().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var downloaded = 0L
                        var previousProgress = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > release.sizeBytes) error("La descarga excede el tamaño anunciado")
                            output.write(buffer, 0, read)
                            val progress = ((downloaded * 100) / release.sizeBytes).toInt()
                            if (progress != previousProgress) {
                                onProgress(progress)
                                previousProgress = progress
                            }
                        }
                        if (downloaded != release.sizeBytes) error("La descarga está incompleta")
                    }
                }
            }
            if (sha256(temp) != expectedSha) error("La integridad del APK no coincide")
            if (destination.exists() && !destination.delete()) error("No se pudo reemplazar el APK")
            if (!temp.renameTo(destination)) temp.copyTo(destination, overwrite = true)
            destination
        } finally {
            temp.delete()
        }
    }

    fun close() {
        client.close()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val RELEASES_URL = "https://api.github.com/repos/neri-gut/Ereader/releases/latest"
        const val MAX_APK_BYTES = 300L * 1024L * 1024L
    }
}

internal fun parseRelease(body: String): ReleaseInfo? {
    val root = JSONObject(body)
    if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
    val version = UpdatePolicy.versionFromTag(root.optString("tag_name")) ?: return null
    val assets = root.optJSONArray("assets") ?: return null
    for (index in 0 until assets.length()) {
        val asset = assets.optJSONObject(index) ?: continue
        if (asset.optString("name") != UpdatePolicy.APK_ASSET_NAME) continue
        val url = asset.optString("browser_download_url")
        if (!UpdatePolicy.isAllowedDownload(url)) return null
        return ReleaseInfo(
            version = version,
            downloadUrl = url,
            expectedSha256 = UpdatePolicy.normalizeSha256(asset.optString("digest")).orEmpty(),
            sizeBytes = asset.optLong("size", -1L)
        )
    }
    return null
}
