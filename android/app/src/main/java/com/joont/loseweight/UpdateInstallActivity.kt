package com.joont.loseweight

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.FileProvider
import com.joont.loseweight.data.update.ApkUpdateVerifier
import java.io.File

/** 从完成通知进入，把已下载的安装包交给系统安装器。 */
class UpdateInstallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(KEY_LOCAL_PATH)
        if (path.isNullOrBlank()) {
            finish()
            return
        }
        val installFile = File(path)
        val cacheRoot = cacheDir.canonicalFile
        val isVerified = runCatching {
            installFile.canonicalFile.let { file ->
                file.parentFile == cacheRoot && ApkUpdateVerifier(this).isValidUpdate(file)
            }
        }.getOrDefault(false)
        if (!isVerified) {
            installFile.delete()
            Toast.makeText(this, "安装包校验失败，请重新检查更新。", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        if (!packageManager.canRequestPackageInstalls()) {
            Toast.makeText(this, "请先允许本应用安装未知应用。", Toast.LENGTH_LONG).show()
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            finish()
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", installFile)
        val install = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(install) }.onFailure {
            Toast.makeText(this, "无法打开安装界面，请到发布页手动下载。", Toast.LENGTH_LONG).show()
        }
        finish()
    }

    companion object {
        const val KEY_LOCAL_PATH = "local_path"
    }
}
