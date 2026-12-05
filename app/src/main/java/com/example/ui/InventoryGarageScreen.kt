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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@Composable
fun InventoryGarageScreen(
    items: List<InventoryItem>,
    cash: Int,
    vehicleBuild: VehicleBuild,
    onEquipItem: (InventoryItem) -> Unit,
    onOpenWeaponShop: () -> Unit,
    onOpenCarShop: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var selectedTab by remember { mutableStateOf(ItemCategory.WEAPON) }
    val filteredItems = remember(items, selectedTab) {
        when (selectedTab) {
            // Inventory shows ONLY Charles's owned firearms (no weapon store inside Inventory)
            ItemCategory.WEAPON -> items.filter { it.category == ItemCategory.WEAPON && it.quantity > 0 }
            ItemCategory.OUTFIT -> items.filter { it.category == ItemCategory.OUTFIT }
            ItemCategory.CONSUMABLE -> items.filter { it.category == ItemCategory.CONSUMABLE }
            ItemCategory.VEHICLE_PART -> emptyList()
        }
    }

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
                    modifier = Modifier.testTag("garage_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("CHARLES'S INVENTORY & WARDROBE", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text("Owned Firearms • Outfits & 3D Hoods • Field Supplies", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }
            }

            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.border(1.dp, EmeraldHud.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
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
            // LEFT PANE: Personal Backpack Tabs + Owned Items
            Column(
                modifier = Modifier
                    .weight(0.62f)
                    .fillMaxHeight()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InventoryTab("MY WEAPONS", ItemCategory.WEAPON, selectedTab) { selectedTab = it }
                    InventoryTab("OUTFITS & HOODS", ItemCategory.OUTFIT, selectedTab) { selectedTab = it }
                    InventoryTab("FIELD GEAR", ItemCategory.CONSUMABLE, selectedTab) { selectedTab = it }
                }

                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        PersonalInventoryCard(
                            item = item,
                            canAfford = cash >= item.valueCredits,
                            onAction = { onEquipItem(item) }
                        )
                    }
                }
            }

            // RIGHT PANE: Active Loadout Summary & Quick Links to Dedicated City Shops
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.38f)
                    .fillMaxHeight()
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("ACTIVE LOADOUT", style = MaterialTheme.typography.labelLarge, color = ElectricAmber)
                    val curWeapon = items.firstOrNull { it.category == ItemCategory.WEAPON && it.isEquipped }
                    val curOutfit = items.firstOrNull { it.category == ItemCategory.OUTFIT && it.isEquipped }
                    Text("Sidearm / Rifle: ${curWeapon?.name ?: "Kestrel 9mm"}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    Text("Style: ${curOutfit?.name ?: "Crimson Leather"}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    Text("Ride: ${vehicleBuild.chassis.displayName} (${vehicleBuild.engine.displayName})", style = MaterialTheme.typography.bodyMedium, color = NeonCyan)

                    Spacer(Modifier.weight(1f))
                    Text("CITY SPECIALIST SHOPS", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Text(
                        text = "New guns are sold exclusively at Tactical Armory [W]. Cars & upgrades are sold at Apex Auto Shop [C].",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    OutlinedButton(
                        onClick = onOpenWeaponShop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("inv_goto_weapon_shop")
                    ) {
                        Icon(Icons.Filled.GpsFixed, contentDescription = "Weapon Shop", tint = CrimsonPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("OPEN WEAPON SHOP [W]", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        onClick = onOpenCarShop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("inv_goto_car_shop")
                    ) {
                        Icon(Icons.Filled.DirectionsCar, contentDescription = "Car Shop", tint = NeonCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("OPEN CAR DEALERSHIP [C]", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryTab(
    label: String,
    category: ItemCategory,
    selected: ItemCategory,
    onSelect: (ItemCategory) -> Unit
) {
    FilterChip(
        selected = selected == category,
        onClick = { onSelect(category) },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = CrimsonPrimary,
            selectedLabelColor = Color.White,
            containerColor = ObsidianSurface,
            labelColor = TextSecondary
        ),
        modifier = Modifier
            .height(48.dp)
            .testTag("tab_${category.name.lowercase()}")
    )
}

@Composable
private fun PersonalInventoryCard(
    item: InventoryItem,
    canAfford: Boolean,
    onAction: () -> Unit
) {
    val owned = item.quantity > 0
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
                    if (item.statSummary.isNotBlank()) {
                        Text(item.statSummary, style = MaterialTheme.typography.labelSmall, color = ElectricAmber)
                    }
                }
                Text(item.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }

            Spacer(Modifier.width(10.dp))

            val btnLabel = when {
                item.isEquipped -> "EQUIPPED"
                item.category == ItemCategory.CONSUMABLE && owned -> "USE (${item.quantity})"
                item.category == ItemCategory.CONSUMABLE -> "RESTOCK $${item.valueCredits}"
                owned -> "EQUIP"
                else -> "UNLOCK $${item.valueCredits}"
            }

            Button(
                onClick = onAction,
                enabled = !item.isEquipped && (owned || canAfford),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        item.isEquipped -> EmeraldHud.copy(alpha = 0.25f)
                        owned -> NeonCyan
                        else -> CrimsonPrimary
                    },
                    contentColor = if (owned && !item.isEquipped) ObsidianBg else Color.White
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("item_action_${item.id}")
            ) {
                if (item.isEquipped) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = "Equipped", tint = EmeraldHud)
                    Spacer(Modifier.width(4.dp))
                } else if (!owned) {
                    Icon(Icons.Filled.Build, contentDescription = "Unlock")
                    Spacer(Modifier.width(4.dp))
                }
                Text(btnLabel, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
