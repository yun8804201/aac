package com.example.pickfullscreen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : AppCompatActivity() {

    private lateinit var photoView: ImageView
    private var currentPhotoUri: Uri? = null

    private val prefs by lazy {
        getSharedPreferences("fullscreen_prefs", Context.MODE_PRIVATE)
    }

    // 使用 OpenDocument 可以申请长期读取权限，切后台或重启后依然能显示
    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                    // 部分图库/文件管理器不支持持久化授权时忽略，当前会话仍可显示
                }
                saveAndShowPhoto(uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        hideSystemBars()

        photoView = findViewById(R.id.photoView)

        // 恢复之前选中的图片
        val savedUriStr = savedInstanceState?.getString(KEY_PHOTO_URI)
            ?: prefs.getString(KEY_PHOTO_URI, null)
        if (!savedUriStr.isNullOrEmpty()) {
            val uri = Uri.parse(savedUriStr)
            if (tryDisplayPhoto(uri)) {
                currentPhotoUri = uri
            }
        }

        // 单击：如果还没有图片，允许选图；已有图片时锁定，单击无反应
        photoView.setOnClickListener {
            if (currentPhotoUri == null) {
                openPhotoPicker()
            }
        }

        // 长按：弹出确认提示，确认后再打开选图
        photoView.setOnLongClickListener {
            confirmChangePhoto()
            true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        currentPhotoUri?.let { outState.putString(KEY_PHOTO_URI, it.toString()) }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun confirmChangePhoto() {
        AlertDialog.Builder(this)
            .setTitle("更换图片")
            .setMessage("当前画面已锁定，是否要更换为其他照片？")
            .setPositiveButton("更换") { _, _ ->
                openPhotoPicker()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun saveAndShowPhoto(uri: Uri) {
        if (tryDisplayPhoto(uri)) {
            currentPhotoUri = uri
            prefs.edit().putString(KEY_PHOTO_URI, uri.toString()).apply()
        }
    }

    private fun tryDisplayPhoto(uri: Uri): Boolean {
        return try {
            photoView.setImageURI(uri)
            photoView.drawable != null
        } catch (_: Exception) {
            false
        }
    }

    private fun openPhotoPicker() {
        pickImageLauncher.launch(arrayOf("image/*"))
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        private const val KEY_PHOTO_URI = "saved_photo_uri"
    }
}
