package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.InventoryItem
import com.example.model.ItemCategory
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextSecondary
import com.example.vehicle.VehicleBuild
import com.example.vehicle.VehicleTuning

private enum class CarShopFilter(val label: String) {
    ALL("ALL MODS"),
    CHASSIS("CARS"),
    ENGINE("ENGINES"),
    SUSPENSION_TIRES("TIRES & AERO")
}

@Composable
fun CarShopScreen(
    items: List<InventoryItem>,
    cash: Int,
    vehicleBuild: VehicleBuild,
    onBuyOrEquip: (InventoryItem) -> Unit,
    onUpdateTuning: (VehicleTuning) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var filter by remember { mutableStateOf(CarShopFilter.ALL) }
    val carItems = remember(items, filter) {
        val base = items.filter { it.category == ItemCategory.VEHICLE_PART || it.id == "cons_nitro" }
        when (filter) {
            CarShopFilter.ALL -> base
            CarShopFilter.CHASSIS -> base.filter { it.statSummary == "CHASSIS" }
            CarShopFilter.ENGINE -> base.filter { it.statSummary == "ENGINE" }
            CarShopFilter.SUSPENSION_TIRES -> base.filter {
                it.statSummary == "SUSPENSION" || it.statSummary == "TIRES" || it.statSummary == "AERO" || it.id == "cons_nitro"
            }
        }
    }
    val specs = vehicleBuild.computeSpecs()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("car_shop_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("APEX AUTO DEALERSHIP & TUNER", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text("Buy Cars • Swap V12 Engines • Tune Suspension & Drift", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }
            }

            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.border(1.dp, EmeraldHud.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = "CREDITS: $$cash",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldHud,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // LEFT PANE: Cars & Performance Upgrades
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarShopFilter.entries.forEach { tab ->
                        FilterChip(
                            selected = filter == tab,
                            onClick = { filter = tab },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan,
                                selectedLabelColor = ObsidianBg,
                                containerColor = ObsidianSurface,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("cshop_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(carItems, key = { it.id }) { item ->
                        val owned = item.quantity > 0
                        val canAfford = cash >= item.valueCredits
                        Surface(
                            color = if (item.isEquipped) ObsidianSurfaceElevated else ObsidianSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (item.isEquipped) NeonCyan else OutlineSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(item.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text(item.statSummary, style = MaterialTheme.typography.labelSmall, color = ElectricAmber)
                                    }
                                    Text(item.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                                Spacer(Modifier.width(10.dp))
                                val btnLabel = when {
                                    item.isEquipped -> "EQUIPPED"
                                    item.category == ItemCategory.CONSUMABLE -> "BUY $${item.valueCredits}"
                                    owned -> "INSTALL"
                                    else -> "BUY $${item.valueCredits}"
                                }
                                Button(
                                    onClick = { onBuyOrEquip(item) },
                                    enabled = !item.isEquipped && ((owned && item.category != ItemCategory.CONSUMABLE) || canAfford),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = when {
                                            item.isEquipped -> EmeraldHud.copy(alpha = 0.26f)
                                            owned && item.category != ItemCategory.CONSUMABLE -> NeonCyan
                                            else -> CrimsonPrimary
                                        },
                                        contentColor = if (owned && item.category != ItemCategory.CONSUMABLE && !item.isEquipped) ObsidianBg else Color.White
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("cshop_action_${item.id}")
                                ) {
                                    Icon(
                                        if (item.isEquipped) Icons.Filled.CheckCircle else Icons.Filled.ShoppingCart,
                                        contentDescription = btnLabel,
                                        tint = if (item.isEquipped) EmeraldHud else Color.White
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(btnLabel, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT PANE: Vehicle Telemetry & Live Handling Tuning
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DirectionsCar, contentDescription = "Active Ride", tint = NeonCyan)
                        Spacer(Modifier.width(8.dp))
                        Text(vehicleBuild.chassis.displayName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    Text(
                        text = "${vehicleBuild.engine.displayName} • ${vehicleBuild.tires.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )

                    Spacer(Modifier.height(10.dp))

                    CarTelemetryBar("TOP SPEED (${specs.topSpeedKmh.toInt()} KM/H)", (specs.topSpeedKmh / 260f).coerceIn(0.1f, 1f), CrimsonPrimary)
                    CarTelemetryBar("ACCELERATION", specs.accelerationRating, ElectricAmber)
                    CarTelemetryBar("HANDLING & GRIP", specs.handlingRating, NeonCyan)
                    CarTelemetryBar("DRIFT ANGLE", specs.driftRating, EmeraldHud)

                    Spacer(Modifier.height(12.dp))
                    Text("LIVE HANDLING TUNING", style = MaterialTheme.typography.labelLarge, color = ElectricAmber)
                    Spacer(Modifier.height(6.dp))

                    CarTuningSlider(
                        label = "Steering Sensitivity (${String.format("%.2f", vehicleBuild.tuning.steeringSensitivity)}x)",
                        value = vehicleBuild.tuning.steeringSensitivity,
                        range = 0.6f..1.5f
                    ) { onUpdateTuning(vehicleBuild.tuning.copy(steeringSensitivity = it)) }

                    CarTuningSlider(
                        label = "Brake Bias Front (${(vehicleBuild.tuning.brakeBiasFront * 100).toInt()}%)",
                        value = vehicleBuild.tuning.brakeBiasFront,
                        range = 0.3f..0.85f
                    ) { onUpdateTuning(vehicleBuild.tuning.copy(brakeBiasFront = it)) }

                    CarTuningSlider(
                        label = "Drift Assist (${(vehicleBuild.tuning.driftAssist * 100).toInt()}%)",
                        value = vehicleBuild.tuning.driftAssist,
                        range = 0f..1f
                    ) { onUpdateTuning(vehicleBuild.tuning.copy(driftAssist = it)) }

                    CarTuningSlider(
                        label = "Suspension Stiffness (${String.format("%.2f", vehicleBuild.tuning.suspensionStiffness)}x)",
                        value = vehicleBuild.tuning.suspensionStiffness,
                        range = 0.7f..1.4f
                    ) { onUpdateTuning(vehicleBuild.tuning.copy(suspensionStiffness = it)) }
                }
            }
        }
    }
}

@Composable
private fun CarTelemetryBar(label: String, value: Float, color: Color) {
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Spacer(Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            color = color,
            trackColor = ObsidianBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun CarTuningSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = NeonCyan,
                activeTrackColor = NeonCyan,
                inactiveTrackColor = ObsidianBg
            )
        )
    }
}
