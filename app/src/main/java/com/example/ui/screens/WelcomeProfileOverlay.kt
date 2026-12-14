package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.APP_VERSION
import com.example.data.model.EveningState
import com.example.data.model.VoterProfile
import com.example.data.model.getVoterProfileSafe
import com.example.data.model.isAdminVoter
import com.example.ui.components.GalaCrownBadgeIcon
import com.example.ui.components.VoterAvatarBadge
import com.example.ui.theme.GalaBgDark
import com.example.ui.theme.GalaChampagne
import com.example.ui.theme.GalaEmerald
import com.example.ui.theme.GalaEmeraldLight
import com.example.ui.theme.GalaGold
import com.example.ui.theme.GalaSlate400
import com.example.ui.theme.GoldGradientBrush
import com.example.ui.theme.LocalGalaColors
import com.example.util.ImageUtils
import kotlinx.coroutines.launch

@Composable
fun WelcomeProfileOverlay(
    evening: EveningState,
    linkedProfileVoter: String? = null,
    googleEmail: String = "",
    googleDisplayName: String = "",
    googlePhotoUrl: String? = null,
    onSelectVoter: (String) -> Unit,
    onCreateProfile: (name: String, bio: String, avatar: String?) -> Unit,
    onEditProfile: (String) -> Unit,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    val gala = LocalGalaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val suggestedFirstName = remember(googleDisplayName, googleEmail, linkedProfileVoter) {
        if (!linkedProfileVoter.isNullOrBlank()) {
            ""
        } else {
            googleDisplayName.trim()
                .substringBefore(' ')
                .trim()
                .uppercase()
                .ifBlank {
                    googleEmail.substringBefore('@')
                        .replace(".", " ")
                        .trim()
                        .substringBefore(' ')
                        .take(16)
                        .uppercase()
                }
        }
    }

    var newName by remember(suggestedFirstName) { mutableStateOf(suggestedFirstName) }
    var newBio by remember { mutableStateOf("") }
    var newAvatar by remember(linkedProfileVoter, googlePhotoUrl) {
        mutableStateOf(if (linkedProfileVoter.isNullOrBlank()) googlePhotoUrl?.takeIf { it.isNotBlank() } else null)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = ImageUtils.compressUriToDataUrl(context, uri, maxSize = 240)
                if (compressed != null) {
                    newAvatar = compressed
                }
            }
        }
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5060914))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(GalaGold.copy(alpha = 0.14f), Color.Transparent),
                        radius = 950f
                    )
                )
        )

        Surface(
            color = gala.card,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .border(1.dp, GalaGold.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("welcome_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Déconnexion Google",
                            tint = gala.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Compte",
                            style = MaterialTheme.typography.labelSmall,
                            color = gala.textSecondary
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("welcome_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fermer l'écran de profil",
                            tint = gala.textSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(GoldGradientBrush)
                        .border(2.dp, GalaChampagne.copy(alpha = 0.6f), RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_crown_icon),
                        contentDescription = "Emblème Miss France",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = evening.editionTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = gala.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (linkedProfileVoter.isNullOrBlank()) {
                            "Associez votre profil de juré à votre compte Google"
                        } else {
                            "Profil associé à votre compte : $linkedProfileVoter"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = gala.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (googleEmail.isNotBlank()) {
                        Surface(
                            color = gala.elevated,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .border(0.75.dp, GalaGold.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                                .testTag("welcome_google_account_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = "Compte Google connecté",
                                    tint = GalaGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = googleEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GalaChampagne,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Existing Jurors Grid/List
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    evening.voters.forEach { voter ->
                        val profile = evening.getVoterProfileSafe(voter)
                        val isLinked = !linkedProfileVoter.isNullOrBlank() && voter.equals(linkedProfileVoter, ignoreCase = true)
                        val isActive = isLinked || voter == evening.activeVoter
                        val isAdmin = evening.isAdminVoter(voter)
                        Surface(
                            color = if (isActive) gala.gold.copy(alpha = 0.14f) else gala.elevated,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .border(
                                    1.dp,
                                    if (isActive) GalaGold.copy(alpha = 0.65f) else gala.cardBorder,
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { onSelectVoter(voter) }
                                .testTag("welcome_voter_$voter")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                VoterAvatarBadge(
                                    voterName = voter,
                                    profile = profile,
                                    size = 46.dp,
                                    fontSize = 16.sp,
                                    isAdmin = isAdmin
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = voter,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = gala.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isAdmin) {
                                            Surface(
                                                color = GalaGold.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.border(
                                                    0.75.dp,
                                                    GalaGold.copy(alpha = 0.55f),
                                                    RoundedCornerShape(999.dp)
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    GalaCrownBadgeIcon(
                                                        tint = GalaGold,
                                                        contentDescription = "Couronne administrateur",
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = "Admin",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold
                                                        ),
                                                        color = GalaChampagne
                                                    )
                                                }
                                            }
                                        }
                                        if (isLinked) {
                                            Surface(
                                                color = GalaEmerald.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.border(
                                                    0.75.dp,
                                                    GalaEmeraldLight.copy(alpha = 0.6f),
                                                    RoundedCornerShape(999.dp)
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "Profil associé à Google",
                                                        tint = GalaEmeraldLight,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Text(
                                                        text = "Associé",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold
                                                        ),
                                                        color = GalaEmeraldLight
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = profile.bio.ifBlank { "Juré officiel" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = gala.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onEditProfile(voter) },
                                    modifier = Modifier.testTag("welcome_edit_$voter")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Modifier le profil de $voter",
                                        tint = gala.champagne,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = gala.cardBorder)

                // Create new profile section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "NOUVEAU MEMBRE DU JURY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = gala.gold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(gala.elevated)
                                .border(1.5.dp, GalaGold.copy(alpha = 0.6f), CircleShape)
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("welcome_new_avatar_picker"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (newAvatar != null) {
                                VoterAvatarBadge(
                                    voterName = newName.ifBlank { "+" },
                                    profile = VoterProfile(avatar = newAvatar, bio = ""),
                                    size = 54.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AddAPhoto,
                                    contentDescription = "Choisir une photo de profil",
                                    tint = gala.champagne,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            placeholder = { Text("Votre prénom (ex: Maman)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = gala.background,
                                unfocusedContainerColor = gala.background,
                                focusedBorderColor = gala.gold,
                                unfocusedBorderColor = gala.cardBorder,
                                focusedTextColor = gala.textPrimary,
                                unfocusedTextColor = gala.textPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("welcome_new_name_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = newBio,
                            onValueChange = { newBio = it },
                            placeholder = { Text("Slogan / Devise du juré (optionnel)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    onCreateProfile(newName, newBio, newAvatar)
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = gala.background,
                                unfocusedContainerColor = gala.background,
                                focusedBorderColor = gala.gold,
                                unfocusedBorderColor = gala.cardBorder,
                                focusedTextColor = gala.textPrimary,
                                unfocusedTextColor = gala.textPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("welcome_new_bio_input")
                        )

                        Button(
                            onClick = { onCreateProfile(newName, newBio, newAvatar) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = GalaBgDark
                            ),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(GoldGradientBrush)
                                .testTag("welcome_create_button")
                        ) {
                            Text(
                                text = "Entrer",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = GalaBgDark
                            )
                        }
                    }
                }

                Text(
                    text = "Version $APP_VERSION • Top 12 Tour 1 & Blocage Strict des Quotas",
                    style = MaterialTheme.typography.labelSmall,
                    color = GalaSlate400,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
