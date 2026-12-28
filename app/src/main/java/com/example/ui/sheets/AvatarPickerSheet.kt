package com.example.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AvatarPresets
import com.example.data.AvatarStorage
import com.example.data.PersonEntity
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.VerifiedTick
import com.example.ui.components.pressClickable
import com.example.ui.theme.HisabTheme
import kotlinx.coroutines.launch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import com.example.data.FemaleAvatarPresets
import com.example.data.MaleAvatarPresets
import com.example.data.normalizeAvatarPreset
import com.example.ui.components.SegmentedControl

/**
 * Reusable avatar selection controls (Photo Picker + Male/Female tabs with 15 generated
 * 3D portraits each + initials option).
 * Used both inline in [NewPersonSheet] and inside [AvatarPickerSheet].
 */
@Composable
fun AvatarPickerControls(
    name: String,
    ownerKey: String,
    selectedPreset: String,
    selectedPhotoPath: String,
    onSelectPreset: (String) -> Unit,
    onPhotoPicked: (String) -> Unit,
    onClearToInitials: () -> Unit,
    allowInitials: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSavingPhoto by remember { mutableStateOf(false) }

    val normalizedSelected = normalizeAvatarPreset(selectedPreset)
    var genderTab by remember(selectedPreset) {
        mutableStateOf(if (normalizedSelected.startsWith("female_")) 1 else 0)
    }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isSavingPhoto = true
            scope.launch {
                val savedPath = AvatarStorage.savePickedPhoto(
                    context = context,
                    uri = uri,
                    ownerKey = ownerKey,
                    previousPhotoPath = selectedPhotoPath
                )
                isSavingPhoto = false
                if (savedPath != null) onPhotoPicked(savedPath)
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isSavingPhoto,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, colors.borderStrong),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("avatar_pick_photo_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = "Choose photo",
                    tint = colors.text,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSavingPhoto) "Loading..." else "Upload photo",
                    color = colors.text,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (allowInitials) {
                TextButton(
                    onClick = onClearToInitials,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("avatar_use_initials_btn")
                ) {
                    Text(
                        text = "Use initial",
                        color = if (selectedPreset.isBlank() && selectedPhotoPath.isBlank()) {
                            colors.text
                        } else {
                            colors.textMuted
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SegmentedControl(
            options = listOf("Male (15)", "Female (15)"),
            selectedIndex = genderTab,
            onSelect = { genderTab = it },
            testTagPrefix = "avatar_gender_tab"
        )
        Spacer(modifier = Modifier.height(12.dp))

        AnimatedContent(
            targetState = genderTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "avatar_gender_grid"
        ) { tab ->
            val presets = if (tab == 0) MaleAvatarPresets else FemaleAvatarPresets
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                presets.chunked(5).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            val isSelected = selectedPhotoPath.isBlank() && normalizedSelected == preset.id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .testTag("avatar_preset_${preset.id}")
                                    .pressClickable(pressedScale = 0.90f) {
                                        onSelectPreset(preset.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) colors.text else colors.border,
                                            shape = CircleShape
                                        )
                                        .padding(if (isSelected) 2.5.dp else 0.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ProfileAvatar(
                                        name = preset.label,
                                        avatarPreset = preset.id,
                                        size = if (isSelected) 51.dp else 56.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modal bottom sheet for viewing/editing either:
 * - A non-app user person's custom avatar (photo or preset or initial)
 * - A verified app user's synced profile picture (read-only informational view)
 * - The current user's own profile picture from Settings
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarPickerSheet(
    title: String,
    name: String,
    ownerKey: String,
    isLockedAppUser: Boolean,
    initialPreset: String,
    initialPhotoPath: String,
    allowInitials: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (avatarPreset: String, avatarPhotoPath: String) -> Unit
) {
    val colors = HisabTheme.colors
    var selectedPreset by remember(initialPreset) { mutableStateOf(initialPreset) }
    var selectedPhotoPath by remember(initialPhotoPath) { mutableStateOf(initialPhotoPath) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text
                )
                if (isLockedAppUser) VerifiedTick()
            }
            Spacer(modifier = Modifier.height(16.dp))

            ProfileAvatar(
                name = name,
                avatarPreset = if (selectedPhotoPath.isBlank()) selectedPreset else "",
                avatarPhotoPath = selectedPhotoPath,
                size = 92.dp,
                showVerifiedRing = isLockedAppUser,
                showVerifiedBadge = isLockedAppUser
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (isLockedAppUser) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.blueSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Synced profile picture",
                                tint = Color(0xFF60A5FA),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "$name is a verified app user, so their profile picture is shown automatically from their account.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryButtonBg,
                        contentColor = colors.primaryButtonFg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        "Got it",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            } else {
                AvatarPickerControls(
                    name = name,
                    ownerKey = ownerKey,
                    selectedPreset = selectedPreset,
                    selectedPhotoPath = selectedPhotoPath,
                    onSelectPreset = {
                        selectedPreset = it
                        selectedPhotoPath = ""
                    },
                    onPhotoPicked = {
                        selectedPhotoPath = it
                        selectedPreset = ""
                    },
                    onClearToInitials = {
                        selectedPreset = ""
                        selectedPhotoPath = ""
                    },
                    allowInitials = allowInitials
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = {
                        onSave(selectedPreset, selectedPhotoPath)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryButtonBg,
                        contentColor = colors.primaryButtonFg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("avatar_save_btn")
                ) {
                    Text(
                        "Save avatar",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

/** Convenience overload for displaying the picker sheet for a [PersonEntity]. */
@Composable
fun PersonAvatarPickerSheet(
    person: PersonEntity,
    onDismiss: () -> Unit,
    onSave: (avatarPreset: String, avatarPhotoPath: String) -> Unit
) {
    AvatarPickerSheet(
        title = if (person.verified) "${person.name}'s profile" else "Avatar for ${person.name}",
        name = person.name,
        ownerKey = person.id,
        isLockedAppUser = person.verified,
        initialPreset = if (person.verified) person.profileAvatarKey else person.avatarPreset,
        initialPhotoPath = if (person.verified) "" else person.avatarPhotoPath,
        allowInitials = true,
        onDismiss = onDismiss,
        onSave = onSave
    )
}
