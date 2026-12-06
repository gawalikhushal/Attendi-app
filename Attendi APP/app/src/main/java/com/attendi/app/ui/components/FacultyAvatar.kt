package com.attendi.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.attendi.app.util.AvatarUtils

@Composable
fun FacultyAvatar(
    name: String,
    photoUri: String?,
    modifier: Modifier = Modifier,
    initials: String = "",
    size: Dp = 44.dp,
    borderColor: Color = Color.Transparent,
    borderWidth: Dp = 0.dp,
    onClick: (() -> Unit)? = null
) {
    val displayInitials = if (initials.isNotBlank()) {
        initials
    } else {
        AvatarUtils.generateInitials(name, "FC")
    }

    val resolvedPhotoUrl = AvatarUtils.normalizePhotoUrl(photoUri)

    val bgGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF1E3A8A), Color(0xFF4338CA))
    )

    val baseModifier = modifier
        .size(size)
        .clip(CircleShape)
        .then(if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, CircleShape) else Modifier)
        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)

    Box(
        modifier = baseModifier.background(bgGradient),
        contentAlignment = Alignment.Center
    ) {
        if (!resolvedPhotoUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(resolvedPhotoUrl)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .crossfade(true)
                    .build(),
                contentDescription = "Faculty Photo of $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
                loading = {
                    Box(
                        modifier = Modifier
                            .size(size)
                            .background(bgGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayInitials,
                            color = Color.White,
                            fontSize = (size.value * 0.38f).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                error = {
                    Box(
                        modifier = Modifier
                            .size(size)
                            .background(bgGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayInitials,
                            color = Color.White,
                            fontSize = (size.value * 0.38f).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
        } else {
            Text(
                text = displayInitials,
                color = Color.White,
                fontSize = (size.value * 0.38f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
