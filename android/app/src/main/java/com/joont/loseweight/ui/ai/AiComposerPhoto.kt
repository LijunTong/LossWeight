package com.joont.loseweight.ui.ai

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.IconActionButton
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.SurfaceSink

/** 输入框附件；预览与待发送 JPEG 来自同一张压缩图，只存在内存中，不进入聊天记录。 */
internal sealed interface AiComposerPhoto {
    val kind: PhotoKind

    data class Preparing(override val kind: PhotoKind) : AiComposerPhoto

    data class Ready(
        override val kind: PhotoKind,
        val preview: ImageBitmap,
        val base64: String,
        val mimeType: String,
    ) : AiComposerPhoto
}

@Composable
internal fun AiComposerPhotoStrip(
    photo: AiComposerPhoto,
    enabled: Boolean,
    onReselect: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLabel = photo.kind == PhotoKind.NUTRITION_LABEL
    val kindTitle = stringResource(if (isLabel) R.string.ai_photo_label_title else R.string.ai_photo_dish_title)
    Row(
        modifier.fillMaxWidth().padding(start = 2.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceSink),
            contentAlignment = Alignment.Center,
        ) {
            when (photo) {
                is AiComposerPhoto.Preparing -> CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Amber,
                    strokeWidth = 2.dp,
                )
                is AiComposerPhoto.Ready -> Image(
                    bitmap = photo.preview,
                    contentDescription = kindTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                kindTitle,
                color = Ink,
                style = AppText.Body,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    if (photo is AiComposerPhoto.Preparing) R.string.ai_photo_processing
                    else R.string.ai_photo_attached_hint,
                ),
                color = Muted,
                style = AppText.Caption,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconActionButton(
            glyph = AppGlyph.REFRESH,
            label = stringResource(R.string.ai_photo_reselect),
            onClick = onReselect,
            enabled = enabled,
            tint = Amber,
        )
        IconActionButton(
            glyph = AppGlyph.CLOSE,
            label = stringResource(R.string.ai_photo_remove_cd),
            onClick = onRemove,
            enabled = enabled,
            tint = Amber,
        )
    }
}
