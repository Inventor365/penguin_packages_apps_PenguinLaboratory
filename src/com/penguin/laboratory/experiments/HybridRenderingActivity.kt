/*
 * Copyright (C) 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.penguin.laboratory.experiments

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.penguin.laboratory.R
import com.penguin.laboratory.ui.LabTheme
import com.penguin.laboratory.ui.SectionHeader
import com.penguin.laboratory.ui.SegmentedBlock
import com.penguin.laboratory.ui.SegmentedGroup
import com.penguin.laboratory.ui.SwitchItem

/**
 * Lunaris' per-app hybrid rendering, read by ActivityManager's HybridRenderingPolicy from these
 * Global settings. Penguin runs apps on Vulkan; the apps picked here start on OpenGL instead.
 * Changing a choice restarts the affected app (SystemUI restarts itself).
 */
object HybridRenderingStore {
    const val ENABLED = "hybrid_rendering"
    const val SYSTEMUI = "hybrid_rendering_systemui"
    const val LAUNCHER = "hybrid_rendering_launcher"
    private const val APPS = "hybrid_rendering_apps"

    fun get(context: Context, key: String) =
        Settings.Global.getInt(context.contentResolver, key, 0) != 0

    fun put(context: Context, key: String, on: Boolean) {
        Settings.Global.putInt(context.contentResolver, key, if (on) 1 else 0)
    }

    fun apps(context: Context): Set<String> =
        Settings.Global.getString(context.contentResolver, APPS)
            ?.split(":")
            ?.filter { it.isNotEmpty() }
            ?.toSet() ?: emptySet()

    fun setApp(context: Context, pkg: String, openGl: Boolean) {
        val apps = apps(context).let { if (openGl) it + pkg else it - pkg }
        Settings.Global.putString(context.contentResolver, APPS, apps.sorted().joinToString(":"))
    }
}

class HybridRenderingActivity : ComponentActivity() {

    private class App(val pkg: String, val label: String, val icon: ImageBitmap)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val apps = loadApps()
        setContent { LabTheme { Screen(apps) } }
    }

    private fun loadApps(): List<App> {
        val size = (40 * resources.displayMetrics.density).toInt()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager
            .queryIntentActivities(launcher, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != packageName }
            .map { info ->
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                packageManager.getApplicationIcon(info).apply {
                    setBounds(0, 0, size, size)
                    draw(Canvas(bitmap))
                }
                App(info.packageName, info.loadLabel(packageManager).toString(), bitmap.asImageBitmap())
            }
            .sortedBy { it.label.lowercase() }
    }

    @Composable
    private fun Screen(apps: List<App>) {
        val context = this
        var enabled by remember { mutableStateOf(HybridRenderingStore.get(context, HybridRenderingStore.ENABLED)) }
        var systemUi by remember { mutableStateOf(HybridRenderingStore.get(context, HybridRenderingStore.SYSTEMUI)) }
        var launcherGl by remember { mutableStateOf(HybridRenderingStore.get(context, HybridRenderingStore.LAUNCHER)) }
        val openGl = remember {
            mutableStateMapOf<String, Boolean>().apply {
                HybridRenderingStore.apps(context).forEach { put(it, true) }
            }
        }
        val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            topBar = {
                MediumFlexibleTopAppBar(
                    title = { Text(stringResource(R.string.hybrid_rendering_title)) },
                    subtitle = { Text(stringResource(R.string.hybrid_rendering_summary)) },
                    navigationIcon = {
                        IconButton(onClick = { finish() }) {
                            Icon(painterResource(R.drawable.ic_back), contentDescription = null)
                        }
                    },
                    colors =
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            LazyColumn(
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = padding.calculateBottomPadding() + 24.dp,
                    )
            ) {
                item {
                    SegmentedGroup {
                        SwitchItem(
                            title = stringResource(R.string.hybrid_rendering_enable),
                            supporting = stringResource(R.string.hybrid_rendering_enable_summary),
                            checked = enabled,
                            onCheckedChange = {
                                HybridRenderingStore.put(context, HybridRenderingStore.ENABLED, it)
                                enabled = it
                            },
                            index = 0,
                            count = 3,
                            icon = R.drawable.materialsymbols_ic_layers_rounded_filled,
                        )
                        SwitchItem(
                            title = stringResource(R.string.hybrid_rendering_systemui),
                            supporting = stringResource(R.string.hybrid_rendering_systemui_summary),
                            checked = systemUi,
                            onCheckedChange = {
                                HybridRenderingStore.put(context, HybridRenderingStore.SYSTEMUI, it)
                                systemUi = it
                            },
                            index = 1,
                            count = 3,
                            icon = R.drawable.materialsymbols_ic_top_panel_open_rounded_filled,
                            enabled = enabled,
                        )
                        SwitchItem(
                            title = stringResource(R.string.hybrid_rendering_launcher),
                            checked = launcherGl,
                            onCheckedChange = {
                                HybridRenderingStore.put(context, HybridRenderingStore.LAUNCHER, it)
                                launcherGl = it
                            },
                            index = 2,
                            count = 3,
                            icon = R.drawable.materialsymbols_ic_apps_rounded_filled,
                            enabled = enabled,
                        )
                    }
                }
                item { SectionHeader(stringResource(R.string.hybrid_rendering_apps)) }
                itemsIndexed(apps, key = { _, app -> app.pkg }) { index, app ->
                    SegmentedBlock(index = index, count = apps.size, modifier = Modifier.padding(bottom = 2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(app.icon, contentDescription = null, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.width(16.dp))
                            Text(
                                app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = openGl[app.pkg] == true,
                                enabled = enabled,
                                onCheckedChange = {
                                    HybridRenderingStore.setApp(context, app.pkg, it)
                                    openGl[app.pkg] = it
                                },
                            )
                        }
                    }
                }
                item {
                    Text(
                        stringResource(R.string.hybrid_rendering_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    )
                }
            }
        }
    }
}
