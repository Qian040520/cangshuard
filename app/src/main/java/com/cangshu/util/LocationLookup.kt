package com.cangshu.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

/**
 * 静默定位（快捷记账用）：
 * GMS Fused 优先，失败回退系统 LocationManager，再逆地理编码为省市区文本；
 * Geocoder 不可用时退化为经纬度文本；未授权或全部失败返回 null（UI 手填）。
 */
object LocationLookup {

    suspend fun resolve(context: Context): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) return null
        val loc = gmsLastLocation(context) ?: platformLastLocation(context) ?: return null
        return withContext(Dispatchers.Default) { reverseGeocode(context, loc) }
    }

    /** GMS 融合定位 lastLocation（国内无 GMS 设备会抛异常/失败） */
    private suspend fun gmsLastLocation(context: Context): android.location.Location? = try {
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.awaitOrNull()
    } catch (e: Exception) {
        null
    }

    /** 系统 LocationManager 兜底（无 GMS 环境），取各 provider 最新一个 */
    @Suppress("MissingPermission")
    private suspend fun platformLastLocation(context: Context): android.location.Location? =
        withContext(Dispatchers.Default) {
            try {
                val lm = context.getSystemService(Context.LOCATION_SERVICE)
                    as? LocationManager ?: return@withContext null
                val providers = try { lm.getProviders(true) } catch (e: Exception) { emptyList() }
                providers.mapNotNull { p ->
                    runCatching { lm.getLastKnownLocation(p) }.getOrNull()
                }.maxByOrNull { it.time }
            } catch (e: Exception) {
                null
            }
        }

    /** 逆地理编码：Geocoder 异常时退化为经纬度文本，绝不因定位崩掉记账流程 */
    private fun reverseGeocode(context: Context, loc: android.location.Location): String = try {
        val gc = Geocoder(context, Locale.CHINA)
        gc.getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()?.let { addr ->
            listOfNotNull(addr.adminArea, addr.locality, addr.subLocality, addr.thoroughfare)
                .joinToString("")
        } ?: "%.4f, %.4f".format(loc.latitude, loc.longitude)
    } catch (e: Exception) {
        "%.4f, %.4f".format(loc.latitude, loc.longitude)
    }

    /** Task 转可挂起（避免额外引入 coroutines-play-services 依赖） */
    private suspend fun <T> Task<T>.awaitOrNull(): T? =
        suspendCancellableCoroutine { cont ->
            addOnSuccessListener { cont.resume(it) }
            addOnFailureListener { cont.resume(null) }
        }
}
