package com.reyvan.roggamebooster

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
        }
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
        webView.loadUrl("file:///android_asset/index.html")
    }

    private fun readBatteryStats(): Pair<Float, Int> {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 350) ?: 350
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 0
        return Pair(tempTenths / 10.0f, pct)
    }

    private fun measurePingMs(): String {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNet = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(activeNet) ?: return "Offline"
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return "Offline"

        return try {
            val start = System.nanoTime()
            Socket().use { sock ->
                sock.connect(InetSocketAddress("1.1.1.1", 53), 600)
            }
            val ms = (System.nanoTime() - start) / 1_000_000.0
            String.format("%.1f ms", ms.coerceAtLeast(1.0))
        } catch (_: Exception) {
            "-- ms"
        }
    }

    inner class AndroidBridge {

        @JavascriptInterface
        fun setLandscapeMode(enable: Boolean) {
            runOnUiThread {
                requestedOrientation = if (enable) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
        }

        @JavascriptInterface
        fun canDrawOverlays(): Boolean {
            return Settings.canDrawOverlays(this@MainActivity)
        }

        @JavascriptInterface
        fun canWriteSettings(): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.System.canWrite(this@MainActivity)
            } else {
                true
            }
        }

        @JavascriptInterface
        fun openOverlayPermission() {
            runOnUiThread {
                Toast.makeText(
                    this@MainActivity,
                    "Aktifkan Tampilkan di atas aplikasi lain",
                    Toast.LENGTH_SHORT
                ).show()
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        @JavascriptInterface
        fun openWriteSettingsPermission() {
            runOnUiThread {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    Toast.makeText(
                        this@MainActivity,
                        "Aktifkan Izinkan mengubah pengaturan sistem",
                        Toast.LENGTH_SHORT
                    ).show()
                    val intent = Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                }
            }
        }

        @JavascriptInterface
        fun getDeviceInfo(): String {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)

            val totalRamGb = String.format("%.1f GB", memInfo.totalMem / (1024.0 * 1024.0 * 1024.0))
            val availRamGb = String.format("%.1f GB", memInfo.availMem / (1024.0 * 1024.0 * 1024.0))
            val usedPercent = if (memInfo.totalMem > 0) {
                (((memInfo.totalMem - memInfo.availMem).toDouble() / memInfo.totalMem.toDouble()) * 100.0).toInt()
            } else {
                0
            }

            val (tempC, batteryPct) = readBatteryStats()
            val pingText = measurePingMs()

            val json = JSONObject()
            json.put("model", "${Build.MANUFACTURER} ${Build.MODEL}")
            json.put("androidVersion", "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            json.put("abi", Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a")
            json.put("totalRam", totalRamGb)
            json.put("availRam", availRamGb)
            json.put("ramUsedPercent", usedPercent)
            json.put("tempC", String.format("%.1f°C", tempC))
            json.put("batteryPct", batteryPct)
            json.put("pingText", pingText)
            json.put("cores", Runtime.getRuntime().availableProcessors())
            return json.toString()
        }

        @JavascriptInterface
        fun getInstalledApps(): String {
            val pm = packageManager
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            val arr = JSONArray()
            for (app in apps) {
                if ((app.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && app.packageName != packageName) {
                    val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
                    if (launchIntent != null) {
                        val pkgInfo = try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                pm.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(0))
                            } else {
                                @Suppress("DEPRECATION")
                                pm.getPackageInfo(app.packageName, 0)
                            }
                        } catch (_: Exception) {
                            null
                        }

                        val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            app.category == ApplicationInfo.CATEGORY_GAME ||
                                ((app.flags and ApplicationInfo.FLAG_IS_GAME) != 0)
                        } else {
                            @Suppress("DEPRECATION")
                            (app.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                        }

                        val obj = JSONObject()
                        obj.put("name", pm.getApplicationLabel(app).toString())
                        obj.put("packageName", app.packageName)
                        obj.put("versionName", pkgInfo?.versionName ?: "1.0")
                        obj.put("isGame", isGame)
                        arr.put(obj)
                    }
                }
            }
            return arr.toString()
        }

        @JavascriptInterface
        fun launchPackage(pkg: String, withHud: Boolean): Boolean {
            return try {
                val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    runOnUiThread {
                        if (withHud) {
                            ensureOverlayAndStart()
                        }
                        startActivity(launchIntent)
                    }
                    true
                } else {
                    false
                }
            } catch (_: Exception) {
                false
            }
        }

        @JavascriptInterface
        fun ensureOverlayAndStart() {
            runOnUiThread {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    openOverlayPermission()
                } else {
                    startService(Intent(this@MainActivity, OverlayService::class.java))
                }
            }
        }

        @JavascriptInterface
        fun stopOverlay() {
            runOnUiThread {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
            }
        }

        @JavascriptInterface
        fun toast(msg: String) {
            runOnUiThread {
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
