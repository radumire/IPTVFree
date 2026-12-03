package com.example.interfaz.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cast.TvCastDevice
import com.example.cast.TvCastManager
import com.example.cast.TvCastType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PlayerDrmOverlay(
    visible: Boolean,
    activeDrmLicenseUrl: String?,
    onApplyLicenseUrl: (String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tempLicenseUrl by remember(visible, activeDrmLicenseUrl) {
        mutableStateOf(activeDrmLicenseUrl ?: "")
    }
    val applyFocusRequester = remember { FocusRequester() }

    LaunchedEffect(visible) {
        if (visible) {
            delay(120L)
            try {
                applyFocusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    val palette = rememberPlayerThemePalette()

    PlayerGlassSidePanel(
        visible = visible,
        badgeText = "DRM",
        title = "Configuración DRM Widevine",
        onDismiss = onDismiss,
        panelWidth = 340.dp,
        testTag = "drm_config_overlay",
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accent.copy(alpha = 0.10f))
                    .border(0.8.dp, palette.accentLight.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "Soporte Nativo de DRM Widevine L3/L1. Introduce o modifica la dirección del servidor de licencias para desencriptar el stream protegido.",
                    color = Color.LightGray,
                    fontSize = 12.5.sp
                )
            }

            OutlinedTextField(
                value = tempLicenseUrl,
                onValueChange = { tempLicenseUrl = it },
                label = { Text("URL de Licencia (Widevine)", fontSize = 12.sp) },
                placeholder = {
                    Text(
                        "https://lic.example.com/widevine",
                        color = Color.LightGray.copy(alpha = 0.45f),
                        fontSize = 12.sp
                    )
                },
                colors = playerGlassTextFieldColors(),
                singleLine = false,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drm_license_url_input")
            )

            if (tempLicenseUrl.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TvButton(
                        onClick = { tempLicenseUrl = "" },
                        containerColor = TV_BUTTON_DANGER_BG.copy(alpha = 0.35f),
                        focusedContainerColor = TV_BUTTON_DANGER_BG.copy(alpha = 0.75f),
                        unfocusedBorderColor = Color(0xFFFF8A80).copy(alpha = 0.35f),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("drm_clear_url_button")
                    ) { isFocused ->
                        Text(
                            text = "Limpiar URL",
                            color = if (isFocused) TV_FOCUSED_TEXT else Color(0xFFFF8A80),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            TvButton(
                onClick = {
                    onApplyLicenseUrl(tempLicenseUrl.trim().ifEmpty { null })
                    onDismiss()
                },
                containerColor = palette.accent.copy(alpha = 0.75f),
                focusedContainerColor = palette.accentLight,
                unfocusedBorderColor = palette.accentLight.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                focusRequester = applyFocusRequester,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("drm_apply_button")
            ) { isFocused ->
                Text(
                    text = "Aplicar y Reiniciar",
                    color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            TvButton(
                onClick = onDismiss,
                containerColor = TV_BUTTON_SECONDARY_BG,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("drm_cancel_button")
            ) { isFocused ->
                Text(
                    text = "Cancelar",
                    color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                    fontSize = 13.sp,
                    fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun PlayerCastOverlay(
    visible: Boolean,
    src: String,
    title: String,
    mediaType: String,
    langSetting: String,
    headers: Map<String, String>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val castManager = remember { TvCastManager.getInstance() }
    val discoveredDevices by castManager.discoveredDevices.collectAsState()
    val savedDevices by castManager.savedDevices.collectAsState()
    val isCasting by castManager.isCasting.collectAsState()
    val currentCastingDevice by castManager.currentCastingDevice.collectAsState()
    val isScanning by castManager.isScanning.collectAsState()
    val scope = rememberCoroutineScope()
    var connectingDeviceId by remember { mutableStateOf<String?>(null) }
    var manualIpText by remember { mutableStateOf("") }
    var rememberThisIp by remember { mutableStateOf(true) }
    var isConnectingDirectIp by remember { mutableStateOf(false) }

    DisposableEffect(visible) {
        if (visible) {
            castManager.startDiscovery(context)
        }
        onDispose {
            castManager.stopDiscovery()
        }
    }

    val castTitle = when (langSetting) {
        "ro" -> "Transmitere Chromecast / TV"
        "en" -> "Cast to Chromecast / TV"
        else -> "Transmitir a Chromecast / TV"
    }

    val allDevices = remember(discoveredDevices, savedDevices) {
        val list = mutableListOf<TvCastDevice>()
        savedDevices.forEach { dev ->
            list.add(dev.copy(isSaved = true))
        }
        discoveredDevices.forEach { dev ->
            val alreadyIn = list.any {
                it.id == dev.id || (!dev.ipAddress.isNullOrBlank() && it.ipAddress == dev.ipAddress)
            }
            if (!alreadyIn) {
                list.add(dev)
            }
        }
        list
    }

    val closeOverlay: () -> Unit = {
        castManager.stopDiscovery()
        onDismiss()
    }

    val palette = rememberPlayerThemePalette()

    PlayerGlassSidePanel(
        visible = visible,
        badgeText = "CAST",
        title = castTitle,
        onDismiss = closeOverlay,
        panelWidth = 380.dp,
        testTag = "cast_devices_overlay",
        modifier = modifier,
        headerActions = {
            if (isScanning) {
                CircularProgressIndicator(
                    color = palette.accentLight,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            IconButton(
                onClick = {
                    castManager.stopDiscovery()
                    castManager.startDiscovery(context)
                },
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.20f))
                    .border(0.8.dp, palette.accentLight.copy(alpha = 0.35f), CircleShape)
                    .testTag("cast_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Re-escanear",
                    tint = palette.accentLight,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("cast_overlay_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            // Active casting session banner
            if (isCasting && currentCastingDevice != null) {
                item(key = "active_cast_banner") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1B3B24).copy(alpha = 0.55f))
                            .border(1.dp, Color(0xFF4CAF50).copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CastConnected,
                                    contentDescription = null,
                                    tint = Color(0xFF4CAF50),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (langSetting == "es") "Transmitiendo en tu TV:" else "Casting to:",
                                        color = Color(0xFFA5D6A7),
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = currentCastingDevice?.name ?: "Smart TV",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            TvButton(
                                onClick = {
                                    castManager.stopCasting()
                                    android.widget.Toast.makeText(
                                        context,
                                        if (langSetting == "es") "Transmisión detenida" else "Casting stopped",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                },
                                containerColor = TV_BUTTON_DANGER_BG.copy(alpha = 0.80f),
                                focusedContainerColor = TV_BUTTON_DANGER_BG,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            ) { isFocused ->
                                Text(
                                    text = if (langSetting == "es") "Detener" else "Stop",
                                    color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Devices section header
            item(key = "devices_header") {
                Text(
                    text = when (langSetting) {
                        "es" -> "📺 Dispositivos en red local (${allDevices.size})"
                        "ro" -> "📺 Dispozitive în rețea (${allDevices.size})"
                        else -> "📺 Devices on local network (${allDevices.size})"
                    },
                    color = palette.accentLight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            if (allDevices.isEmpty()) {
                item(key = "devices_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent.copy(alpha = 0.08f))
                            .border(0.8.dp, palette.accentLight.copy(alpha = 0.20f), RoundedCornerShape(10.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    color = palette.accentLight,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = when (langSetting) {
                                        "es" -> "Buscando Chromecast, Android TV y Smart TV..."
                                        "ro" -> "Căutare Chromecast, Android TV și Smart TV..."
                                        else -> "Scanning for Chromecast, Android TV & Smart TV..."
                                    },
                                    color = Color.LightGray,
                                    fontSize = 11.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                Text(
                                    text = when (langSetting) {
                                        "es" -> "No se detectaron dispositivos automáticamente.\nPuedes conectar directamente por IP abajo."
                                        "ro" -> "Nu s-au detectat dispozitive automat.\nPuteți conecta direct prin IP mai jos."
                                        else -> "No devices found automatically.\nYou can connect directly via IP below."
                                    },
                                    color = Color.LightGray,
                                    fontSize = 11.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = allDevices,
                    key = { index, dev -> "cast_${dev.id}_$index" }
                ) { index, dev ->
                    val isConnectingThis = connectingDeviceId == dev.id
                    var isFocused by remember { mutableStateOf(false) }
                    val itemBg = playerGlassItemBg(isFocused = isFocused, isSelected = dev.isSaved || isConnectingThis)
                    val itemBorder = if (dev.isSaved && !isFocused) {
                        Color(0xFFFFD54F).copy(alpha = 0.55f)
                    } else {
                        playerGlassItemBorder(isFocused = isFocused, isSelected = isConnectingThis)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("cast_device_item_$index")
                            .tvCardFocusable(
                                shape = RoundedCornerShape(10.dp),
                                scaleFocused = 1.02f,
                                elevationFocused = 4.dp,
                                unfocusedBorderColor = itemBorder,
                                onFocusChange = { isFocused = it },
                                onClick = {
                                    if (connectingDeviceId == null && !isConnectingDirectIp) {
                                        connectingDeviceId = dev.id
                                        android.widget.Toast.makeText(
                                            context,
                                            if (langSetting == "es") "Conectando con ${dev.name}..." else "Connecting to ${dev.name}...",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                        scope.launch {
                                            val ok = castManager.castToDevice(context, dev, src, title, headers, mediaType)
                                            connectingDeviceId = null
                                            if (ok) {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    if (langSetting == "es") "Transmitiendo a ${dev.name}" else "Streaming to ${dev.name}",
                                                    android.widget.Toast.LENGTH_LONG
                                                ).show()
                                                closeOverlay()
                                            } else {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    if (langSetting == "es") "No se pudo conectar a ${dev.name}. Verifica que la TV esté encendida."
                                                    else "Could not connect to ${dev.name}. Check TV status.",
                                                    android.widget.Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    }
                                }
                            )
                            .background(itemBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (dev.type == TvCastType.CHROMECAST) Icons.Default.CastConnected else Icons.Default.Tv,
                                contentDescription = null,
                                tint = when {
                                    dev.type == TvCastType.DLNA_TV -> Color(0xFF00E676)
                                    dev.isSaved -> Color(0xFFFFD54F)
                                    else -> palette.accentLight
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = dev.name,
                                        color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (dev.isSaved) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("⭐", fontSize = 10.sp)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (dev.type == TvCastType.DLNA_TV) {
                                            Color(0xFF1B5E20).copy(alpha = 0.80f)
                                        } else {
                                            Color(0xFF0D47A1).copy(alpha = 0.80f)
                                        },
                                        modifier = Modifier.padding(top = 2.dp, end = 6.dp)
                                    ) {
                                        Text(
                                            text = if (dev.type == TvCastType.DLNA_TV) "DLNA TV" else "Cast",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = dev.ipAddress ?: "Wi-Fi",
                                        color = Color.LightGray.copy(alpha = 0.75f),
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                            if (isConnectingThis) {
                                CircularProgressIndicator(
                                    color = Color(0xFF4CAF50),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                if (!dev.ipAddress.isNullOrBlank() && dev.type != TvCastType.DLNA_TV) {
                                    TvButton(
                                        onClick = {
                                            connectingDeviceId = dev.id
                                            scope.launch {
                                                val ok = castManager.castToDevice(
                                                    context, dev, src, title, headers, mediaType, forceDlna = true
                                                )
                                                connectingDeviceId = null
                                                if (ok) {
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "Transmitiendo vía DLNA a ${dev.name}",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                    closeOverlay()
                                                } else {
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "No se detectó receptor DLNA en ${dev.name}. Toca la tarjeta para conectar por Google Cast.",
                                                        android.widget.Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            }
                                        },
                                        containerColor = palette.accent.copy(alpha = 0.55f),
                                        focusedContainerColor = palette.accent,
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.padding(end = 6.dp)
                                    ) {
                                        Text(
                                            text = "DLNA",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Transmitir",
                                    tint = if (dev.type == TvCastType.DLNA_TV) Color(0xFF00E676) else Color(0xFF4CAF50),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Direct IP Connection section (translucent glass card)
            item(key = "direct_ip_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.panelBgTop)
                        .border(0.8.dp, palette.accentLight.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Router,
                                contentDescription = null,
                                tint = palette.accentLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (langSetting == "es") "Conectar por IP Directa" else "Direct IP Connection",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }

                        OutlinedTextField(
                            value = manualIpText,
                            onValueChange = { manualIpText = it.trim() },
                            placeholder = {
                                Text(
                                    "Ej. 192.168.1.150",
                                    fontSize = 11.5.sp,
                                    color = Color.LightGray.copy(alpha = 0.5f)
                                )
                            },
                            singleLine = true,
                            colors = playerGlassTextFieldColors(accentColor = palette.accentLight),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cast_manual_ip_input")
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = rememberThisIp,
                                onCheckedChange = { rememberThisIp = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = palette.accentLight,
                                    uncheckedColor = Color.LightGray.copy(alpha = 0.6f)
                                )
                            )
                            Text(
                                text = if (langSetting == "es") "Recordar TV" else "Remember TV",
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }

                        TvButton(
                            onClick = {
                                if (manualIpText.isNotBlank()) {
                                    isConnectingDirectIp = true
                                    android.widget.Toast.makeText(
                                        context,
                                        if (langSetting == "es") "Conectando por DLNA a $manualIpText..." else "Connecting via DLNA to $manualIpText...",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    scope.launch {
                                        val ok = castManager.castToDirectIp(
                                            context = context,
                                            ipAddress = manualIpText,
                                            videoUrl = src,
                                            title = title,
                                            headers = headers,
                                            saveDevice = rememberThisIp,
                                            mediaType = mediaType,
                                            preferDlna = true
                                        )
                                        isConnectingDirectIp = false
                                        if (ok) {
                                            android.widget.Toast.makeText(
                                                context,
                                                if (langSetting == "es") "Transmitiendo vía DLNA a $manualIpText" else "Streaming via DLNA to $manualIpText",
                                                android.widget.Toast.LENGTH_LONG
                                            ).show()
                                            closeOverlay()
                                        } else {
                                            android.widget.Toast.makeText(
                                                context,
                                                if (langSetting == "es") "No se detectó receptor DLNA en $manualIpText. Si es Android TV o Nvidia Shield, pulsa 'Transmitir por Chromecast'."
                                                else "No DLNA service found on $manualIpText. If it's an Android TV, use 'Stream via Chromecast'.",
                                                android.widget.Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                }
                            },
                            enabled = manualIpText.isNotBlank() && !isConnectingDirectIp,
                            containerColor = palette.accent.copy(alpha = 0.65f),
                            focusedContainerColor = palette.accent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("cast_dlna_direct_button")
                        ) { isFocused ->
                            Icon(imageVector = Icons.Default.Tv, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (langSetting == "es") "Transmitir por DLNA" else "Stream via DLNA",
                                color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TvButton(
                            onClick = {
                                if (manualIpText.isNotBlank()) {
                                    isConnectingDirectIp = true
                                    android.widget.Toast.makeText(
                                        context,
                                        if (langSetting == "es") "Conectando por Cast a $manualIpText..." else "Connecting via Cast to $manualIpText...",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    scope.launch {
                                        val ok = castManager.castToDirectIp(
                                            context = context,
                                            ipAddress = manualIpText,
                                            videoUrl = src,
                                            title = title,
                                            headers = headers,
                                            saveDevice = rememberThisIp,
                                            mediaType = mediaType,
                                            preferDlna = false
                                        )
                                        isConnectingDirectIp = false
                                        if (ok) {
                                            android.widget.Toast.makeText(
                                                context,
                                                if (langSetting == "es") "Transmitiendo por Cast a $manualIpText" else "Streaming to $manualIpText",
                                                android.widget.Toast.LENGTH_LONG
                                            ).show()
                                            closeOverlay()
                                        } else {
                                            android.widget.Toast.makeText(
                                                context,
                                                if (langSetting == "es") "No se pudo conectar por Cast a $manualIpText."
                                                else "Could not connect to $manualIpText.",
                                                android.widget.Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                }
                            },
                            enabled = manualIpText.isNotBlank() && !isConnectingDirectIp,
                            containerColor = Color(0xFF1976D2).copy(alpha = 0.65f),
                            focusedContainerColor = Color(0xFF1976D2),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("cast_chromecast_direct_button")
                        ) { isFocused ->
                            Icon(imageVector = Icons.Default.Cast, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (langSetting == "es") "Transmitir por Chromecast" else "Stream via Chromecast",
                                color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
