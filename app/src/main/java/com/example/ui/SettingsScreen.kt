package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AppThemeKey
import com.example.model.BanglaFontOption
import com.example.model.DarkModePreference
import com.example.model.PageOrientation
import com.example.model.PaperSize
import com.example.model.UserPreferences
import com.example.model.toBanglaDigits
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    userEmail: String?,
    onSavePreferences: (UserPreferences) -> Unit,
    onUpdateFontQuick: (BanglaFontOption) -> Unit,
    onUpdateThemeQuick: (AppThemeKey, DarkModePreference) -> Unit,
    onPickLogoUri: (android.net.Uri) -> Unit,
    onRemoveLogo: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var instName by remember(preferences.institutionName) { mutableStateOf(preferences.institutionName) }
    var instSubtitle by remember(preferences.institutionSubtitle) { mutableStateOf(preferences.institutionSubtitle) }
    var watermarkEnabled by remember(preferences.watermarkEnabled) { mutableStateOf(preferences.watermarkEnabled) }
    var watermarkText by remember(preferences.watermarkText) { mutableStateOf(preferences.watermarkText) }
    var watermarkOpacity by remember(preferences.watermarkOpacity) { mutableFloatStateOf(preferences.watermarkOpacity.toFloat()) }
    var includeAnswerKey by remember(preferences.includeAnswerKey) { mutableStateOf(preferences.includeAnswerKey) }
    var includeExplanations by remember(preferences.includeExplanations) { mutableStateOf(preferences.includeExplanations) }
    var defaultPaperSize by remember(preferences.defaultPaperSize) { mutableStateOf(preferences.paperSizeOption()) }
    var defaultOrientation by remember(preferences.defaultOrientation) { mutableStateOf(preferences.orientationOption()) }
    var defaultColumns by remember(preferences.defaultColumns) { mutableStateOf(preferences.defaultColumns) }

    LaunchedEffect(preferences) {
        instName = preferences.institutionName
        instSubtitle = preferences.institutionSubtitle
        watermarkEnabled = preferences.watermarkEnabled
        watermarkText = preferences.watermarkText
        watermarkOpacity = preferences.watermarkOpacity.toFloat()
        includeAnswerKey = preferences.includeAnswerKey
        includeExplanations = preferences.includeExplanations
        defaultPaperSize = preferences.paperSizeOption()
        defaultOrientation = preferences.orientationOption()
        defaultColumns = preferences.defaultColumns
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickLogoUri(uri)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Institution Branding & Logo
            item {
                ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "প্রতিষ্ঠানের তথ্য, লোগো ও ওয়াটারমার্ক",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (preferences.logoLocalPath.isNotBlank() && File(preferences.logoLocalPath).exists()) {
                                AsyncImage(
                                    model = File(preferences.logoLocalPath),
                                    contentDescription = "প্রতিষ্ঠানের লোগো",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = "লোগো নেই",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("pick_logo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = "লোগো বাছাই",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("লোগো যুক্ত/পরিবর্তন করুন")
                                }
                            }

                            if (preferences.logoLocalPath.isNotBlank()) {
                                IconButton(
                                    onClick = onRemoveLogo,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "লোগো সরান",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = instName,
                            onValueChange = { instName = it },
                            label = { Text("প্রতিষ্ঠানের নাম") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = instSubtitle,
                            onValueChange = { instSubtitle = it },
                            label = { Text("ঠিকানা / উপ-শিরোনাম") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("প্রশ্নপত্রে ওয়াটারমার্ক দেখান", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = watermarkEnabled,
                                onCheckedChange = { watermarkEnabled = it },
                                modifier = Modifier.testTag("watermark_switch")
                            )
                        }

                        if (watermarkEnabled) {
                            OutlinedTextField(
                                value = watermarkText,
                                onValueChange = { watermarkText = it },
                                label = { Text("ওয়াটারমার্ক টেক্সট") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "ওয়াটারমার্ক স্বচ্ছতা: ${toBanglaDigits((watermarkOpacity * 100).roundToInt().toString())}%",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = watermarkOpacity,
                                onValueChange = { watermarkOpacity = it },
                                valueRange = 0.03f..0.35f
                            )
                        }
                    }
                }
            }

            // 2. Font Picker
            item {
                ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.TextFields, contentDescription = "ফন্ট", tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "সকল প্রশ্নের ফন্ট বাছাই করুন",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        BanglaFontOption.entries.forEach { font ->
                            val selected = preferences.fontOption() == font
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    )
                                    .clickable { onUpdateFontQuick(font) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = font.displayNameBn,
                                        fontFamily = font.composeFamily(),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "নমুনা: সোনার বাংলা আমি তোমায় ভালোবাসি — ১, ২, ৩, ৪",
                                        fontFamily = font.composeFamily(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "নির্বাচিত",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Customized App Theme
            item {
                ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, contentDescription = "থিম", tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "কাস্টমাইজড অ্যাপ থিম",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppThemeKey.entries.forEach { theme ->
                                val selected = preferences.themeOption() == theme
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateThemeQuick(theme, preferences.darkModeOption()) },
                                    label = { Text(theme.displayNameBn) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(Color(theme.accentHex))
                                        )
                                    }
                                )
                            }
                        }

                        Text("ডিসপ্লে মোড", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DarkModePreference.entries.forEach { mode ->
                                FilterChip(
                                    selected = preferences.darkModeOption() == mode,
                                    onClick = { onUpdateThemeQuick(preferences.themeOption(), mode) },
                                    label = { Text(mode.labelBn) }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Default PDF & Answer Key Settings + Save CTA
            item {
                ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ডিফল্ট পিডিএফ ও উত্তরমালা সেটিংস",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text("ডিফল্ট কাগজের মাপ", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaperSize.entries.forEach { size ->
                                FilterChip(
                                    selected = defaultPaperSize == size,
                                    onClick = { defaultPaperSize = size },
                                    label = { Text(size.name) }
                                )
                            }
                        }

                        Text("পৃষ্ঠার দিক (Orientation)", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PageOrientation.entries.forEach { ori ->
                                FilterChip(
                                    selected = defaultOrientation == ori,
                                    onClick = { defaultOrientation = ori },
                                    label = { Text(ori.labelBn) }
                                )
                            }
                        }

                        Text("কলাম সংখ্যা", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 3).forEach { col ->
                                FilterChip(
                                    selected = defaultColumns == col,
                                    onClick = { defaultColumns = col },
                                    label = { Text("${toBanglaDigits(col.toString())} কলাম") }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("উত্তরমালা (Answer Key) যুক্ত করুন")
                            Switch(checked = includeAnswerKey, onCheckedChange = { includeAnswerKey = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("প্রশ্নের বিস্তারিত ব্যাখ্যা যুক্ত করুন")
                            Switch(checked = includeExplanations, onCheckedChange = { includeExplanations = it })
                        }

                        Button(
                            onClick = {
                                onSavePreferences(
                                    preferences.copy(
                                        institutionName = instName,
                                        institutionSubtitle = instSubtitle,
                                        watermarkEnabled = watermarkEnabled,
                                        watermarkText = watermarkText,
                                        watermarkOpacity = watermarkOpacity.toDouble(),
                                        defaultPaperSize = defaultPaperSize.name,
                                        defaultOrientation = defaultOrientation.name,
                                        defaultColumns = defaultColumns,
                                        includeAnswerKey = includeAnswerKey,
                                        includeExplanations = includeExplanations
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_preferences_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "সংরক্ষণ")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("সকল সেটিংস সংরক্ষণ করুন")
                        }
                    }
                }
            }

            // 5. Account & Sign Out
            item {
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "অ্যাকাউন্ট",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("লগ-ইন করা অ্যাকাউন্ট", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = userEmail ?: "Google User",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "সাইন আউট",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("সাইন আউট")
                        }
                    }
                }
            }
        }
    }
}
