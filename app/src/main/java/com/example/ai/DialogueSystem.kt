package com.example.ai

import com.example.model.DistrictId
import com.example.model.MissionInfo
import com.example.model.Vec3

data class DialogueChoice(
    val text: String,
    val nextNodeId: String?, // null closes dialogue
    val rewardCash: Int = 0,
    val unlockMissionId: String? = null,
    val startCombat: Boolean = false
)

data class DialogueNode(
    val id: String,
    val speakerId: String,
    val speakerName: String,
    val voiceProfile: VoiceProfile,
    val line: String,
    val choices: List<DialogueChoice>
)

data class DialogueTree(
    val id: String,
    val rootNodeId: String,
    val nodes: Map<String, DialogueNode>
)

enum class VoiceProfile(val pitch: Float, val rate: Float) {
    MARCUS_BROKER(0.76f, 0.92f),
    ELENA_VIPER(1.18f, 1.08f),
    SGT_VANCE(0.68f, 0.88f),
    KAI_WHISPER(1.04f, 1.15f),
    CITIZEN_LOCAL(1.02f, 1.03f),
    PLAYER_CHARLES(0.90f, 1.0f)
}

object DialogueRepository {

    val storyMissions: List<MissionInfo> = listOf(
        MissionInfo(
            id = "mission_harbor_run",
            title = "Dockside Smuggler Run",
            description = "Meet Elena 'Viper' at Harbor Docks and inspect the modular twin-turbo rig.",
            targetDistrict = DistrictId.HARBOR,
            targetPos = Vec3(-140f, 0f, 140f),
            rewardCash = 1800,
            rewardScore = 1200,
            mapLetter = "M"
        ),
        MissionInfo(
            id = "mission_bank_robbery",
            title = "Pacific Reserve Bank Robbery",
            description = "Breach Pacific Reserve Bank, crack the vault under heat, and escape to the Redwood Safehouse.",
            targetDistrict = DistrictId.DOWNTOWN,
            targetPos = Vec3(40f, 0f, 38f),
            rewardCash = 12000,
            rewardScore = 6500,
            mapLetter = "B"
        ),
        MissionInfo(
            id = "mission_armored_convoy",
            title = "Armored Convoy Ambush",
            description = "Intercept the Syndicate Armored Convoy in Foundry & neutralize its heavy escort squad.",
            targetDistrict = DistrictId.FOUNDRY,
            targetPos = Vec3(120f, 0f, 60f),
            rewardCash = 8500,
            rewardScore = 4800,
            mapLetter = "A"
        ),
        MissionInfo(
            id = "mission_hood_turf",
            title = "Crimson Hood Turf War",
            description = "Patrol the West Side Hoods and clear the Syndicate Enforcers shaking down residents.",
            targetDistrict = DistrictId.DOWNTOWN,
            targetPos = Vec3(-76f, 0f, 48f),
            rewardCash = 2200,
            rewardScore = 1600,
            mapLetter = "H"
        ),
        MissionInfo(
            id = "mission_sea_boardwalk",
            title = "Harbor Sea Pier Sweep",
            description = "Head south to the ocean Harbor Piers and secure the coastal boardwalk crates.",
            targetDistrict = DistrictId.HARBOR,
            targetPos = Vec3(-120f, 0f, 326f),
            rewardCash = 2500,
            rewardScore = 1900,
            mapLetter = "P"
        ),
        MissionInfo(
            id = "mission_foundry_showdown",
            title = "Revenge at the Foundry",
            description = "Confront Sgt. Vance in Industrial Foundry and dismantle the Syndicate barrels.",
            targetDistrict = DistrictId.FOUNDRY,
            targetPos = Vec3(145f, 0f, 145f),
            rewardCash = 3500,
            rewardScore = 2500,
            mapLetter = "V"
        ),
        MissionInfo(
            id = "mission_speedway_record",
            title = "Speedway Apex Trial",
            description = "Hit the Desert Speedway stunt ramps and reach 135+ km/h.",
            targetDistrict = DistrictId.DESERT_SPEEDWAY,
            targetPos = Vec3(150f, 0f, -120f),
            rewardCash = 2400,
            rewardScore = 1800,
            mapLetter = "S"
        ),
        MissionInfo(
            id = "mission_outer_ring_escape",
            title = "Outer Ring Heat Run",
            description = "Blaze through the Redwood Outer Ring Highway at 140+ km/h.",
            targetDistrict = DistrictId.REDWOOD,
            targetPos = Vec3(-300f, 0f, -180f),
            rewardCash = 3200,
            rewardScore = 2600,
            mapLetter = "R"
        )
    )

    val trees: Map<String, DialogueTree> = mapOf(
        "dlg_marcus" to DialogueTree(
            id = "dlg_marcus",
            rootNodeId = "n1",
            nodes = mapOf(
                "n1" to DialogueNode(
                    id = "n1",
                    speakerId = "npc_marcus",
                    speakerName = "Marcus 'The Broker'",
                    voiceProfile = VoiceProfile.MARCUS_BROKER,
                    line = "You came back to Revenge City with a price on your head, Charles. Ready to hit the Pacific Reserve Bank or take down a Syndicate armored convoy?",
                    choices = listOf(
                        DialogueChoice("Set up the Bank Robbery [B] (+$12K)", "n2_bank"),
                        DialogueChoice("Mark the Armored Convoy [A] (+$8.5K)", null, rewardCash = 400, unlockMissionId = "mission_armored_convoy"),
                        DialogueChoice("I'm starting with Harbor Docks [M]", "n2_revenge"),
                        DialogueChoice("What's happening in the West Side Hoods [H]?", "n2_hoods")
                    )
                ),
                "n2_bank" to DialogueNode(
                    id = "n2_bank",
                    speakerId = "npc_marcus",
                    speakerName = "Marcus 'The Broker'",
                    voiceProfile = VoiceProfile.MARCUS_BROKER,
                    line = "Pacific Reserve sits just southeast of the plaza. Gear up at the Tactical Armory first, drill the vault under fire, then floor a fast car to the Redwood Safehouse!",
                    choices = listOf(
                        DialogueChoice("Lock In Bank Robbery [B] (+$600 Prep)", null, rewardCash = 600, unlockMissionId = "mission_bank_robbery"),
                        DialogueChoice("Tell me about Sgt. Vance [V]", "n2_intel")
                    )
                ),
                "n2_revenge" to DialogueNode(
                    id = "n2_revenge",
                    speakerId = "npc_marcus",
                    speakerName = "Marcus 'The Broker'",
                    voiceProfile = VoiceProfile.MARCUS_BROKER,
                    line = "Bold words, Charles. Hit the Harbor Docks and see Elena. Her Car Dealership mods will keep you ahead of Vance's enforcers. Take this advance.",
                    choices = listOf(
                        DialogueChoice("Accept Dockside Contract [M] (+$500)", null, rewardCash = 500, unlockMissionId = "mission_harbor_run"),
                        DialogueChoice("Any tips on Vance?", "n2_intel")
                    )
                ),
                "n2_hoods" to DialogueNode(
                    id = "n2_hoods",
                    speakerId = "npc_marcus",
                    speakerName = "Marcus 'The Broker'",
                    voiceProfile = VoiceProfile.MARCUS_BROKER,
                    line = "Syndicate muscle has been squeezing the brick apartment hoods west of Downtown. Clean them out and the locals will back you, Charles.",
                    choices = listOf(
                        DialogueChoice("Take Hood Turf Contract [H] (+$400)", null, rewardCash = 400, unlockMissionId = "mission_hood_turf"),
                        DialogueChoice("Send me to Pacific Reserve Bank [B].", "n2_bank")
                    )
                ),
                "n2_intel" to DialogueNode(
                    id = "n2_intel",
                    speakerId = "npc_marcus",
                    speakerName = "Marcus 'The Broker'",
                    voiceProfile = VoiceProfile.MARCUS_BROKER,
                    line = "Sgt. Vance patrols the Industrial Foundry day and night. Hit his explosive fuel drums to break his armor, or buy an Apex Carbine at the Weapon Shop.",
                    choices = listOf(
                        DialogueChoice("Take Bank Robbery instead [B]", "n2_bank"),
                        DialogueChoice("Watch my back. I'm moving [V].", null, unlockMissionId = "mission_foundry_showdown")
                    )
                )
            )
        ),
        "dlg_elena" to DialogueTree(
            id = "dlg_elena",
            rootNodeId = "e1",
            nodes = mapOf(
                "e1" to DialogueNode(
                    id = "e1",
                    speakerId = "npc_elena",
                    speakerName = "Elena 'Viper'",
                    voiceProfile = VoiceProfile.ELENA_VIPER,
                    line = "About time you rolled into Harbor Docks, Charles! That Interceptor chassis is clean, but if you want real drift angle and nitro punch, swap the suspension.",
                    choices = listOf(
                        DialogueChoice("What setup works best for Desert Speedway?", "e2_tune"),
                        DialogueChoice("Sweep the Harbor Sea Piers (+$550)", null, rewardCash = 550, unlockMissionId = "mission_sea_boardwalk"),
                        DialogueChoice("Thanks Elena, I'll check the Modular Garage.", null, rewardCash = 650, unlockMissionId = "mission_speedway_record")
                    )
                ),
                "e2_tune" to DialogueNode(
                    id = "e2_tune",
                    speakerId = "npc_elena",
                    speakerName = "Elena 'Viper'",
                    voiceProfile = VoiceProfile.ELENA_VIPER,
                    line = "Pair Track Slicks with the Twin-Turbo V8 and tighten your suspension stiffness. When you hit those desert ramps, hit Nitro right before takeoff!",
                    choices = listOf(
                        DialogueChoice("Lock in Speedway Trial (+$650)", null, rewardCash = 650, unlockMissionId = "mission_speedway_record"),
                        DialogueChoice("See you around.", null)
                    )
                )
            )
        ),
        "dlg_vance" to DialogueTree(
            id = "dlg_vance",
            rootNodeId = "v1",
            nodes = mapOf(
                "v1" to DialogueNode(
                    id = "v1",
                    speakerId = "npc_vance",
                    speakerName = "Sgt. Vance",
                    voiceProfile = VoiceProfile.SGT_VANCE,
                    line = "You've got nerve walking into my Foundry, Charles! Drop your weapons and surrender the city keys, or my squad opens fire!",
                    choices = listOf(
                        DialogueChoice("Never. Draw your weapon!", null, startCombat = true),
                        DialogueChoice("Let's settle this on the streets later.", null)
                    )
                )
            )
        ),
        "dlg_kai" to DialogueTree(
            id = "dlg_kai",
            rootNodeId = "k1",
            nodes = mapOf(
                "k1" to DialogueNode(
                    id = "k1",
                    speakerId = "npc_kai",
                    speakerName = "Kai 'Whisper'",
                    voiceProfile = VoiceProfile.KAI_WHISPER,
                    line = "Yo Charles! Watch the NPC shifts after sunset—Syndicate patrols double in the Foundry, while locals hit the West Side Hoods and Harbor Piers.",
                    choices = listOf(
                        DialogueChoice("Where are the sea boardwalk crates?", "k2_loot"),
                        DialogueChoice("Lock in Outer Ring Heat Run (+$350)", null, rewardCash = 350, unlockMissionId = "mission_outer_ring_escape"),
                        DialogueChoice("Good intel. Here's my respect (+$250)", null, rewardCash = 250)
                    )
                ),
                "k2_loot" to DialogueNode(
                    id = "k2_loot",
                    speakerId = "npc_kai",
                    speakerName = "Kai 'Whisper'",
                    voiceProfile = VoiceProfile.KAI_WHISPER,
                    line = "Look for glowing cyan supply crates along the ocean Harbor Piers and inside the brick apartment hoods—they refill armor and drop $450 cash.",
                    choices = listOf(
                        DialogueChoice("Heading to the Sea Piers (+$250)", null, rewardCash = 250, unlockMissionId = "mission_sea_boardwalk")
                    )
                )
            )
        )
    )
}
