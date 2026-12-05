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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.example.model.WeaponType
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextSecondary

@Composable
fun WeaponShopScreen(
    items: List<InventoryItem>,
    cash: Int,
    equippedWeapon: WeaponType,
    onBuyOrEquip: (InventoryItem) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val shopItems = remember(items) {
        items.filter { it.category == ItemCategory.WEAPON || it.id == "cons_armor" || it.id == "cons_medkit" }
    }
    var inspectedWeapon by remember(equippedWeapon) { mutableStateOf(equippedWeapon) }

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
                    modifier = Modifier.testTag("weapon_shop_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("REVENGE TACTICAL ARMORY", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text("Licensed Firearms • Body Armor • Heist Loadout", style = MaterialTheme.typography.labelSmall, color = CrimsonPrimary)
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
            // LEFT PANE: Firearms & Tactical Gear Stock
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(0.60f)
                    .fillMaxHeight()
            ) {
                items(shopItems, key = { it.id }) { item ->
                    val owned = item.quantity > 0
                    val canAfford = cash >= item.valueCredits
                    val wMatch = WeaponType.entries.firstOrNull { it.id == item.id }

                    Surface(
                        onClick = { if (wMatch != null) inspectedWeapon = wMatch },
                        color = if (item.isEquipped) ObsidianSurfaceElevated else ObsidianSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (item.isEquipped) CrimsonPrimary else OutlineSubtle,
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
                            val label = when {
                                item.isEquipped -> "EQUIPPED"
                                item.category == ItemCategory.CONSUMABLE -> "BUY $${item.valueCredits}"
                                owned -> "EQUIP"
                                else -> "BUY $${item.valueCredits}"
                            }
                            Button(
                                onClick = {
                                    if (wMatch != null) inspectedWeapon = wMatch
                                    onBuyOrEquip(item)
                                },
                                enabled = !item.isEquipped && ((owned && item.category == ItemCategory.WEAPON) || canAfford),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = when {
                                        item.isEquipped -> EmeraldHud.copy(alpha = 0.28f)
                                        owned && item.category == ItemCategory.WEAPON -> NeonCyan
                                        else -> CrimsonPrimary
                                    },
                                    contentColor = if (owned && item.category == ItemCategory.WEAPON && !item.isEquipped) ObsidianBg else Color.White
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("wshop_action_${item.id}")
                            ) {
                                Icon(
                                    if (item.isEquipped) Icons.Filled.CheckCircle else Icons.Filled.ShoppingCart,
                                    contentDescription = label,
                                    tint = if (item.isEquipped) EmeraldHud else Color.White
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // RIGHT PANE: Ballistics Inspector
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.40f)
                    .fillMaxHeight()
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.GpsFixed, contentDescription = "Ballistics", tint = CrimsonPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(inspectedWeapon.displayName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    Text(
                        text = if (inspectedWeapon == equippedWeapon) "CURRENTLY HOLSTERED BY CHARLES" else "STOREFRONT DISPLAY MODEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricAmber
                    )
                    Spacer(Modifier.height(4.dp))
                    BallisticStatBar("STOPPING POWER (${inspectedWeapon.damage.toInt()} DMG)", (inspectedWeapon.damage / 75f).coerceIn(0.1f, 1f), CrimsonPrimary)
                    BallisticStatBar("FIRE RATE (${(1000f / inspectedWeapon.fireRateMs).toInt()} RPS)", (160f / inspectedWeapon.fireRateMs.toFloat()).coerceIn(0.15f, 1f), ElectricAmber)
                    BallisticStatBar("EFFECTIVE RANGE (${inspectedWeapon.range.toInt()}M)", (inspectedWeapon.range / 70f).coerceIn(0.08f, 1f), NeonCyan)
                    BallisticStatBar("ACCURACY", (1f - inspectedWeapon.spread * 4.2f).coerceIn(0.2f, 1f), EmeraldHud)

                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Tip: Stock up on Apex Plasma Carbine & Armor Plates before breaching the Pacific Reserve Bank [B]!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun BallisticStatBar(label: String, fraction: Float, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Spacer(Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = color,
            trackColor = ObsidianBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}
