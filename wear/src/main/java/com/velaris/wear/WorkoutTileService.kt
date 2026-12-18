package com.velaris.wear

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders.AndroidActivity
import androidx.wear.protolayout.ActionBuilders.AndroidStringExtra
import androidx.wear.protolayout.ActionBuilders.LaunchAction
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.Box
import androidx.wear.protolayout.LayoutElementBuilders.Column
import androidx.wear.protolayout.LayoutElementBuilders.FontStyle
import androidx.wear.protolayout.LayoutElementBuilders.Spacer
import androidx.wear.protolayout.LayoutElementBuilders.Text
import androidx.wear.protolayout.ModifiersBuilders.Background
import androidx.wear.protolayout.ModifiersBuilders.Clickable
import androidx.wear.protolayout.ModifiersBuilders.Corner
import androidx.wear.protolayout.ModifiersBuilders.Modifiers
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService

class WorkoutTileService : TileService() {
    override fun onTileRequest(requestParams: TileRequest) = CallbackToFutureAdapter.getFuture<Tile> { future ->
        val app = application as VelarisApplication
        val program = app.programs().firstOrNull { it.id == app.lastProgram.value }
        val activity = AndroidActivity.Builder()
            .setPackageName(packageName)
            .setClassName(MainActivity::class.java.name)
        if (program != null) {
            activity.addKeyToExtraMapping(EXTRA_TILE_PROGRAM, AndroidStringExtra.Builder().setValue(program.id).build())
            activity.addKeyToExtraMapping(EXTRA_TILE_TOKEN, AndroidStringExtra.Builder().setValue(app.tileToken).build())
        }
        val clickable = Clickable.Builder()
            .setId("workout")
            .setOnClick(LaunchAction.Builder().setAndroidActivity(activity.build()).build())
            .build()

        val content = Column.Builder()
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(tileText("Velaris", 15f, 0xFFA8EDCB.toInt()))
            .addContent(Spacer.Builder().setHeight(dp(7f)).build())
        if (program != null) {
            content.addContent(tileText(program.titleRu, 16f, 0xFFF0F7F2.toInt(), 2))
            content.addContent(tileText(formatDuration(program.totalActiveDurationMs), 14f, 0xFFB9CBC4.toInt()))
        } else {
            content.addContent(tileText("Тренировки", 16f, 0xFFF0F7F2.toInt()))
        }
        content.addContent(Spacer.Builder().setHeight(dp(8f)).build())
        content.addContent(
            Box.Builder()
                .setWidth(dp(132f))
                .setHeight(dp(48f))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(
                    Modifiers.Builder()
                        .setClickable(clickable)
                        .setBackground(
                            Background.Builder()
                                .setColor(argb(0xFFA8EDCB.toInt()))
                                .setCorner(Corner.Builder().setRadius(dp(24f)).build())
                                .build()
                        )
                        .build()
                )
                .addContent(tileText(if (program == null) "К программам" else "Повторить", 14f, 0xFF08251B.toInt()))
                .build()
        )
        val layout = Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(Modifiers.Builder().setBackground(Background.Builder().setColor(argb(0xFF090F0D.toInt())).build()).build())
            .addContent(content.setWidth(dp(148f)).build())
            .build()

        future.set(Tile.Builder().setResourcesVersion("1").setTileTimeline(Timeline.fromLayoutElement(layout)).build())
        "Velaris tile"
    }

    override fun onTileResourcesRequest(requestParams: ResourcesRequest) = CallbackToFutureAdapter.getFuture<Resources> { future ->
        future.set(Resources.Builder().setVersion("1").build())
        "Velaris tile resources"
    }

    private fun tileText(text: String, size: Float, color: Int, lines: Int = 1): Text =
        Text.Builder()
            .setText(text)
            .setMaxLines(lines)
            .setMultilineAlignment(LayoutElementBuilders.TEXT_ALIGN_CENTER)
            .setFontStyle(FontStyle.Builder().setSize(sp(size)).setColor(argb(color)).build())
            .build()

    companion object {
        internal const val EXTRA_TILE_PROGRAM = "com.velaris.wear.tile.PROGRAM"
        internal const val EXTRA_TILE_TOKEN = "com.velaris.wear.tile.TOKEN"
    }
}
