package com.attendi.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import kotlin.math.abs

private val avatarColors = listOf(
    Pair(Color(0xFF4F46E5), Color(0xFF7C3AED)),
    Pair(Color(0xFF2563EB), Color(0xFF0284C7)),
    Pair(Color(0xFF059669), Color(0xFF10B981)),
    Pair(Color(0xFFD97706), Color(0xFFF59E0B)),
    Pair(Color(0xFFDC2626), Color(0xFFF43F5E)),
    Pair(Color(0xFF7C2D12), Color(0xFFB45309)),
    Pair(Color(0xFF4338CA), Color(0xFF6366F1)),
    Pair(Color(0xFF0D9488), Color(0xFF14B8A6))
)

@Composable
fun StudentAvatar(
    name: String,
    photoUri: String?,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    borderColor: Color = Color(0xFFE2E8F0),
    borderWidth: Dp = 3.dp
) {
    val initials = AvatarUtils.generateInitials(name, "ST")
    val resolvedPhotoUrl = AvatarUtils.normalizePhotoUrl(photoUri)
    val colorPair = avatarColors[abs(name.hashCode()) % avatarColors.size]
    val gradient = Brush.linearGradient(colors = listOf(colorPair.first, colorPair.second))

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(borderWidth, borderColor, CircleShape)
            .background(gradient),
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
                contentDescription = "Photo of $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
                loading = {
                    Box(
                        modifier = Modifier
                            .size(size)
                            .background(gradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            color = Color.White,
                            fontSize = (size.value * 0.36f).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                error = {
                    Box(
                        modifier = Modifier
                            .size(size)
                            .background(gradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            color = Color.White,
                            fontSize = (size.value * 0.36f).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
        } else {
            Text(
                text = initials,
                color = Color.White,
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
