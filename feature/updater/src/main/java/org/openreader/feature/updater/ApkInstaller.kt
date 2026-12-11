package org.openreader.feature.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

class ApkInstaller(private val context: Context) {

    fun install(apk: File): InstallResult {
        validate(apk)
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settings)
            return InstallResult.PERMISSION_REQUIRED
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.updater",
            apk
        )
        val install = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(install)
        return InstallResult.STARTED
    }

    private fun validate(apk: File) {
        val manager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive = manager.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw SecurityException("APK inválido")
        val installed = manager.getPackageInfo(context.packageName, flags)
        if (archive.packageName != installed.packageName) {
            throw SecurityException("El paquete no corresponde a OpenReader")
        }
        val archiveVersion = if (Build.VERSION.SDK_INT >= 28) {
            archive.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archive.versionCode.toLong()
        }
        val installedVersion = if (Build.VERSION.SDK_INT >= 28) {
            installed.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            installed.versionCode.toLong()
        }
        if (archiveVersion <= installedVersion) {
            throw SecurityException("La actualización debe tener una versión posterior")
        }
        val currentSigners = signers(installed)
        val archiveSigners = signers(archive)
        val sameSigner = currentSigners.size == archiveSigners.size && currentSigners.indices.all { index ->
            currentSigners[index].contentEquals(archiveSigners[index])
        }
        if (!sameSigner) throw SecurityException("La firma no coincide con la instalación actual")
    }

    private fun signers(info: PackageInfo): List<ByteArray> {
        val signatures: Array<out Signature> = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners.orEmpty()
        } else {
            @Suppress("DEPRECATION")
            info.signatures.orEmpty()
        }
        return signatures.map { it.toByteArray() }
    }

    private companion object {
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}

enum class InstallResult {
    STARTED,
    PERMISSION_REQUIRED
}
