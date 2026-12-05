package com.example.engine

import com.example.ai.Blackboard
import com.example.ai.DialogueRepository
import com.example.ai.NpcActor
import com.example.ai.NpcAiState
import com.example.ai.NpcArchetype
import com.example.ai.NpcBrainFactory
import com.example.ai.TrafficLaneNavigator
import com.example.ai.VoiceProfile
import com.example.model.BlipType
import com.example.model.DistrictId
import com.example.model.GameControlMode
import com.example.model.GraphicsQuality
import com.example.model.HudSnapshot
import com.example.model.MissionInfo
import com.example.model.OutfitStyle
import com.example.model.RadarBlip
import com.example.model.Vec3
import com.example.model.WeaponType
import com.example.vehicle.ChassisModule
import com.example.vehicle.VehicleBuild
import com.example.vehicle.VehicleInput
import com.example.vehicle.VehiclePhysicsController
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Particle3D(
    var pos: Vec3,
    var vel: Vec3,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    var r: Float,
    var g: Float,
    var b: Float
)

data class TracerBeam(
    val start: Vec3,
    val end: Vec3,
    var life: Float,
    val r: Float,
    val g: Float,
    val b: Float
)

data class PlayerInputState(
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val sprint: Boolean = false,
    val steer: Float = 0f,
    val throttle: Float = 0f,
    val brake: Float = 0f,
    val handbrake: Boolean = false,
    val nitro: Boolean = false
)

class CitySimulation {

    val lock = Any()

    // Player On-Foot State
    var playerPos: Vec3 = Vec3(0f, 0f, -6f)
    var playerVelY: Float = 0f
    var playerYawDeg: Float = 0f
    var playerWalkCycle: Float = 0f
    var playerMoveSpeed: Float = 0f
    var cameraYawDeg: Float = 0f
    var cameraPitchDeg: Float = 18f

    // Player Stats
    var controlMode: GameControlMode = GameControlMode.ON_FOOT
    var health: Float = 100f
    var maxHealth: Float = 100f
    var armor: Float = 60f
    var maxArmor: Float = 100f
    var cash: Int = 1800
    var score: Int = 0
    var wantedLevel: Int = 0
    var wantedDecayTimer: Float = 0f
    var equippedWeapon: WeaponType = WeaponType.PISTOL
    var equippedOutfit: OutfitStyle = OutfitStyle.CRIMSON_REBEL
    var lastFireTimeMs: Long = 0L

    var topSpeedReachedKmh: Int = 0
    var totalStuntScore: Int = 0
    var completedMissionIds = mutableSetOf<String>()
    var activeMission: MissionInfo? = DialogueRepository.storyMissions.firstOrNull()
    var cratesLootedCount: Int = 0
    var bankHeistStage: Int = 0 // 0=approach/breach, 1=drill vault, 2=escape to safehouse
    var bankVaultProgress: Float = 0f
    private var lastVaultNotifyStep: Int = -1

    // World Clock (starts at cinematic dusk 18.5h)
    var timeOfDayHours: Float = 18.5f
    var graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH

    // Vehicles
    val playerCar = VehiclePhysicsController(
        id = "car_player",
        initialPos = Vec3(5.5f, 0f, 2f),
        initialYawDeg = 20f,
        build = VehicleBuild(),
        isPlayerCar = true
    )

    val trafficNavigators = mutableMapOf<String, TrafficLaneNavigator>()
    val trafficCars: MutableList<VehiclePhysicsController> = createHeavyTrafficFleet()

    private fun createHeavyTrafficFleet(): MutableList<VehiclePhysicsController> {
        data class SpawnSpec(val id: String, val x: Float, val z: Float, val yaw: Float, val chassis: ChassisModule)
        val specs = listOf(
            // Central Downtown Boulevards (Heavy Trucks, SUVs, Pickups & Street Cars)
            SpawnSpec("car_traffic_1", 0f, 24f, 0f, ChassisModule.IRONCLAD_MUSCLE),
            SpawnSpec("car_traffic_2", 60f, -36f, 180f, ChassisModule.APEX_SUPERCAR),
            SpawnSpec("car_traffic_3", -60f, 36f, 0f, ChassisModule.SENTINEL_SUV),
            SpawnSpec("car_traffic_4", 24f, -60f, 90f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_5", -24f, 60f, 270f, ChassisModule.TITAN_TRUCK),
            SpawnSpec("car_traffic_6", 0f, -92f, 180f, ChassisModule.INTERCEPTOR_COUPE),
            SpawnSpec("car_traffic_7", -60f, -28f, 0f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_8", 60f, 28f, 180f, ChassisModule.TITAN_TRUCK),
            SpawnSpec("car_traffic_9", -96f, 0f, 90f, ChassisModule.SENTINEL_SUV),
            SpawnSpec("car_traffic_10", 96f, 0f, 270f, ChassisModule.APEX_SUPERCAR),
            // West & East Neighborhood Hoods + Bank Corridor
            SpawnSpec("car_traffic_11", -120f, 44f, 0f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_12", -60f, 96f, 180f, ChassisModule.IRONCLAD_MUSCLE),
            SpawnSpec("car_traffic_13", 60f, 92f, 0f, ChassisModule.SENTINEL_SUV),
            SpawnSpec("car_traffic_14", 36f, 60f, 90f, ChassisModule.INTERCEPTOR_COUPE),
            SpawnSpec("car_traffic_15", -36f, -60f, 270f, ChassisModule.SENTINEL_SUV),
            SpawnSpec("car_traffic_16", -120f, -40f, 180f, ChassisModule.TITAN_TRUCK),
            SpawnSpec("car_traffic_17", 120f, -36f, 0f, ChassisModule.TITAN_TRUCK),
            SpawnSpec("car_traffic_18", -150f, 60f, 90f, ChassisModule.BAJA_OFFROADER),
            SpawnSpec("car_traffic_19", 150f, 60f, 270f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_20", -60f, 150f, 0f, ChassisModule.SENTINEL_SUV),
            // Harbor Sea Coastal Avenues & Industrial Foundry Haulers
            SpawnSpec("car_traffic_21", -120f, 148f, 180f, ChassisModule.TITAN_TRUCK),
            SpawnSpec("car_traffic_22", -180f, 140f, 0f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_23", -156f, 180f, 90f, ChassisModule.INTERCEPTOR_COUPE),
            SpawnSpec("car_traffic_24", -216f, 120f, 270f, ChassisModule.SENTINEL_SUV),
            SpawnSpec("car_traffic_25", 120f, 148f, 0f, ChassisModule.TITAN_TRUCK),
            SpawnSpec("car_traffic_26", 180f, 140f, 180f, ChassisModule.TITAN_TRUCK),
            SpawnSpec("car_traffic_27", 150f, 120f, 90f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_28", 210f, 180f, 270f, ChassisModule.BAJA_OFFROADER),
            // Redwood Heights & Desert Speedway Corridors
            SpawnSpec("car_traffic_29", -120f, -150f, 0f, ChassisModule.SENTINEL_SUV),
            SpawnSpec("car_traffic_30", -180f, -148f, 180f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_31", -150f, -180f, 90f, ChassisModule.BAJA_OFFROADER),
            SpawnSpec("car_traffic_32", 120f, -150f, 0f, ChassisModule.APEX_SUPERCAR),
            SpawnSpec("car_traffic_33", 180f, -150f, 180f, ChassisModule.IRONCLAD_MUSCLE),
            SpawnSpec("car_traffic_34", 150f, -180f, 270f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_35", 210f, -120f, 90f, ChassisModule.SENTINEL_SUV),
            SpawnSpec("car_traffic_36", -240f, 28f, 0f, ChassisModule.TITAN_TRUCK),
            // Outer City & Sea Promenade Ring Highway (±300m) Heavy Flow
            SpawnSpec("car_traffic_37", 300f, -90f, 0f, ChassisModule.TITAN_TRUCK),
            SpawnSpec("car_traffic_38", 300f, 150f, 180f, ChassisModule.APEX_SUPERCAR),
            SpawnSpec("car_traffic_39", -300f, 90f, 180f, ChassisModule.SENTINEL_SUV),
            SpawnSpec("car_traffic_40", -300f, -150f, 0f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_41", -150f, 300f, 90f, ChassisModule.BAJA_OFFROADER),
            SpawnSpec("car_traffic_42", 150f, 300f, 270f, ChassisModule.TITAN_TRUCK),
            SpawnSpec("car_traffic_43", 90f, -300f, 90f, ChassisModule.ATLAS_PICKUP),
            SpawnSpec("car_traffic_44", -120f, -300f, 270f, ChassisModule.SENTINEL_SUV),
            // Mission Armored Convoy Lead
            SpawnSpec("car_convoy_lead", 120f, 60f, 180f, ChassisModule.SENTINEL_SUV)
        )
        val result = mutableListOf<VehiclePhysicsController>()
        for (s in specs) {
            val (snappedPos, nav) = TrafficLaneNavigator.snapTrafficSpawn(s.id, Vec3(s.x, 0f, s.z), s.yaw)
            trafficNavigators[s.id] = nav
            result.add(
                VehiclePhysicsController(
                    id = s.id,
                    initialPos = snappedPos,
                    initialYawDeg = s.yaw,
                    build = VehicleBuild(chassis = s.chassis),
                    isPlayerCar = false
                )
            )
        }
        return result
    }

    val convoyLeadCar: VehiclePhysicsController
        get() = trafficCars.first { it.id == "car_convoy_lead" }

    var activeVehicle: VehiclePhysicsController = playerCar

    // Props, NPCs, FX
    val props: MutableList<InteractiveProp> = WorldMap.createInitialProps()
    val npcs: MutableList<NpcActor> = createWorldNpcs()
    val particles = mutableListOf<Particle3D>()
    val tracers = mutableListOf<TracerBeam>()
    val cutsceneDirector = CutsceneDirector()

    var inputState = PlayerInputState()
    private var statusBanner: String? = null
    private var statusBannerTimer: Float = 0f
    private var ambientChatterCooldown: Float = 8f

    var onHapticPulse: (() -> Unit)? = null
    var onMissionCompleted: ((MissionInfo) -> Unit)? = null
    var onFootstepAudio: ((surfaceType: Int, isSprint: Boolean) -> Unit)? = null
    var onWeaponAudio: ((WeaponType) -> Unit)? = null
    var onExplosionAudio: (() -> Unit)? = null
    var onCrashAudio: ((Float) -> Unit)? = null
    var onPickupAudio: (() -> Unit)? = null
    var onAmbientVoice: ((speaker: String, line: String, profile: VoiceProfile) -> Unit)? = null

    fun setStatusBanner(msg: String, duration: Float = 3.2f) {
        synchronized(lock) {
            statusBanner = msg
            statusBannerTimer = duration
        }
    }

    fun advanceTimeOfDay(hours: Float = 6f) {
        synchronized(lock) {
            timeOfDayHours = (timeOfDayHours + hours) % 24f
            val phase = when {
                timeOfDayHours in 5.5f..8.5f -> "DAWN"
                timeOfDayHours in 8.5f..17.0f -> "DAYLIGHT"
                timeOfDayHours in 17.0f..20.5f -> "GOLDEN DUSK"
                else -> "NIGHTFALL"
            }
            statusBanner = "TIME ADVANCED: $phase"
            statusBannerTimer = 2.0f
        }
    }

    fun step(dt: Float, fps: Int) {
        val safeDt = dt.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            // Visible 24h Day/Night cycle (1 in-game hour = 4 real seconds -> 96s full cycle)
            timeOfDayHours = (timeOfDayHours + safeDt / 4.0f) % 24f

            if (statusBannerTimer > 0f) {
                statusBannerTimer -= safeDt
                if (statusBannerTimer <= 0f) statusBanner = null
            }
            if (ambientChatterCooldown > 0f) {
                ambientChatterCooldown -= safeDt
            }

            if (wantedLevel > 0) {
                wantedDecayTimer += safeDt
                if (wantedDecayTimer > 16f) {
                    wantedLevel = (wantedLevel - 1).coerceAtLeast(0)
                    wantedDecayTimer = 0f
                }
            }

            // Update Player
            if (controlMode == GameControlMode.DRIVING) {
                val stuntEarned = activeVehicle.step(
                    safeDt,
                    VehicleInput(
                        throttle = inputState.throttle,
                        brake = inputState.brake,
                        steer = inputState.steer,
                        handbrake = inputState.handbrake,
                        nitro = inputState.nitro
                    ),
                    WorldMap.buildings
                )
                if (stuntEarned > 0) {
                    totalStuntScore += stuntEarned
                    score += stuntEarned
                    cash += stuntEarned / 4
                    statusBanner = "STUNT AIR! +$stuntEarned PTS (+$${stuntEarned / 4})"
                    statusBannerTimer = 2.8f
                }
                val kmh = activeVehicle.speedKmh.toInt()
                if (kmh > topSpeedReachedKmh) topSpeedReachedKmh = kmh
                playerPos = activeVehicle.pos
                playerYawDeg = activeVehicle.yawDeg

                // Drift score & sparks
                if (activeVehicle.isDrifting) {
                    score += (safeDt * 45f).toInt()
                    if (particles.size < graphicsQuality.maxParticles) {
                        spawnParticle(
                            activeVehicle.pos + Vec3(0f, 0.2f, 0f),
                            Vec3((Math.random().toFloat() - 0.5f) * 3f, 1.5f, (Math.random().toFloat() - 0.5f) * 3f),
                            0.35f, 0.25f, 0.85f, 0.85f, 0.9f
                        )
                    }
                }
            } else {
                stepOnFoot(safeDt)
            }

            // Update Heavy Traffic Cars with intelligent road-lane keeping, intersections & pedestrian yielding
            val allCars = listOf(playerCar) + trafficCars
            if (graphicsQuality.enableTraffic) {
                val pedestrians = buildList {
                    if (controlMode == GameControlMode.ON_FOOT) add(playerPos)
                    for (n in npcs) {
                        if (n.blackboard.health > 0f) add(n.pos)
                    }
                }
                for (tCar in trafficCars) {
                    if (tCar === activeVehicle && controlMode == GameControlMode.DRIVING) continue

                    val nav = trafficNavigators.getOrPut(tCar.id) {
                        TrafficLaneNavigator.snapTrafficSpawn(tCar.id, tCar.pos, tCar.yawDeg).second
                    }
                    val trafficInput = nav.computeInput(tCar, safeDt, allCars, pedestrians)
                    tCar.step(safeDt, trafficInput, WorldMap.buildings)

                    if (abs(tCar.pos.x) > 314f || abs(tCar.pos.z) > 314f) {
                        tCar.pos = Vec3(
                            tCar.pos.x.coerceIn(-300f, 300f),
                            0f,
                            tCar.pos.z.coerceIn(-300f, 300f)
                        )
                        nav.laneYawDeg = (nav.laneYawDeg + 180f) % 360f
                        tCar.yawDeg = nav.laneYawDeg
                    }
                }

                // Resolve vehicle-to-vehicle collisions for active car & nearby traffic
                val playerCarImpact = if (controlMode == GameControlMode.DRIVING) {
                    maxOf(
                        activeVehicle.lastImpactStrength,
                        activeVehicle.resolveVehicleCollisions(allCars)
                    )
                } else {
                    0f
                }
                if (playerCarImpact > 0.22f) {
                    onCrashAudio?.invoke(playerCarImpact)
                    onHapticPulse?.invoke()
                }
                for (tCar in trafficCars) {
                    if (tCar !== activeVehicle && (tCar.pos - playerPos).lengthXZ() < 95f) {
                        tCar.resolveVehicleCollisions(trafficCars)
                    }
                }
            }

            // Interactive Prop collisions (barrels, crates, cones)
            stepProps(safeDt)

            // Update NPC Behavior Trees with crowd separation + oncoming vehicle curb-awareness
            val carStates = allCars.map { Pair(it.pos, it.vel) }
            val npcPositions = npcs.filter { it.blackboard.health > 0f }.map { it.pos }
            for (npc in npcs) {
                npc.blackboard.timeOfDayHours = timeOfDayHours
                npc.blackboard.playerPos = playerPos
                npc.blackboard.playerWantedLevel = wantedLevel
                npc.blackboard.distanceToPlayer = (npc.pos - playerPos).lengthXZ()
                npc.update(safeDt, WorldMap.buildings, npcPositions, carStates)

                if (npc.blackboard.pendingShotFired) {
                    npc.blackboard.pendingShotFired = false
                    val muzzle = npc.pos + Vec3(0f, 1.35f, 0f)
                    val target = playerPos + Vec3(0f, 1.15f, 0f)
                    tracers.add(TracerBeam(muzzle, target, 0.14f, 1f, 0.22f, 0.25f))
                    onWeaponAudio?.invoke(WeaponType.PISTOL)
                    applyDamageToPlayer(if (npc.archetype == NpcArchetype.STORY_BOSS) 9f else 5f)
                }
            }

            // Ambient spoken & subtitled street chatter from lively citizens & neighborhood guards
            if (ambientChatterCooldown <= 0f && statusBanner == null) {
                val nearbyCitizen = npcs.firstOrNull {
                    it.archetype == NpcArchetype.CIVILIAN &&
                        it.blackboard.health > 0f &&
                        it.blackboard.distanceToPlayer < 8.5f &&
                        it.blackboard.alertLevel < 0.2f
                }
                val nearbyHostile = npcs.firstOrNull {
                    it.archetype == NpcArchetype.SYNDICATE_ENFORCER &&
                        it.blackboard.health > 0f &&
                        it.blackboard.isHostileToPlayer &&
                        it.blackboard.distanceToPlayer < 14f
                }
                if (nearbyHostile != null) {
                    val line = "Hold it right there, Charles! Syndicate turf!"
                    statusBanner = "Enforcer: \"$line\""
                    statusBannerTimer = 2.6f
                    ambientChatterCooldown = 16f
                    onAmbientVoice?.invoke("Syndicate Enforcer", line, VoiceProfile.SGT_VANCE)
                } else if (nearbyCitizen != null && controlMode == GameControlMode.ON_FOOT) {
                    val lines = listOf(
                        "Evening air out by the Harbor Sea feels incredible.",
                        "Stay sharp around the West Side Hoods after sundown.",
                        "Elena down at Harbor Docks tunes twin-turbo beasts!",
                        "Watch the heavy cross-traffic on Downtown Plaza!",
                        "Heard Charles is back to take the Foundry from Vance."
                    )
                    val line = lines[kotlin.math.abs(nearbyCitizen.id.hashCode()) % lines.size]
                    statusBanner = "Citizen: \"$line\""
                    statusBannerTimer = 2.6f
                    ambientChatterCooldown = 15f
                    onAmbientVoice?.invoke("Citizen", line, VoiceProfile.CITIZEN_LOCAL)
                }
            }

            // Update Mission Dynamics & Objective Completion
            stepMissionDynamics(safeDt)
            checkMissionCompletion()

            // Update Particles & Tracers
            val pIt = particles.iterator()
            while (pIt.hasNext()) {
                val p = pIt.next()
                p.life -= safeDt
                if (p.life <= 0f) {
                    pIt.remove()
                } else {
                    p.pos = p.pos + p.vel * safeDt
                    p.vel = p.vel.copy(y = p.vel.y - 9.8f * safeDt)
                }
            }
            val tIt = tracers.iterator()
            while (tIt.hasNext()) {
                val t = tIt.next()
                t.life -= safeDt
                if (t.life <= 0f) tIt.remove()
            }
        }
    }

    private fun stepOnFoot(dt: Float) {
        val mag = sqrt(inputState.moveX * inputState.moveX + inputState.moveY * inputState.moveY)
        if (mag > 0.08f) {
            val camRad = Math.toRadians(cameraYawDeg.toDouble()).toFloat()
            val forward = Vec3(sin(camRad), 0f, cos(camRad))
            val right = Vec3(-cos(camRad), 0f, sin(camRad))
            val wish = (forward * (-inputState.moveY) + right * inputState.moveX).normalized()
            val speed = if (inputState.sprint) 10.5f else 5.8f
            playerMoveSpeed = speed * mag.coerceAtMost(1f)
            playerYawDeg = Math.toDegrees(atan2(wish.x.toDouble(), wish.z.toDouble())).toFloat()

            val nextX = (playerPos.x + wish.x * playerMoveSpeed * dt).coerceIn(-WorldMap.WORLD_HALF_SIZE, WorldMap.WORLD_HALF_SIZE)
            val nextZ = (playerPos.z + wish.z * playerMoveSpeed * dt).coerceIn(-WorldMap.WORLD_HALF_SIZE, WorldMap.WORLD_HALF_SIZE)
            var resolved = Vec3(nextX, playerPos.y, nextZ)
            for (b in WorldMap.buildings) {
                if (resolved.x in (b.pos.x - b.halfExtents.x - 0.6f)..(b.pos.x + b.halfExtents.x + 0.6f) &&
                    resolved.z in (b.pos.z - b.halfExtents.z - 0.6f)..(b.pos.z + b.halfExtents.z + 0.6f)
                ) {
                    resolved = playerPos
                    break
                }
            }
            val prevStepCount = (playerWalkCycle / Math.PI.toFloat()).toInt()
            playerPos = resolved
            playerWalkCycle += playerMoveSpeed * dt * 2.4f
            val nextStepCount = (playerWalkCycle / Math.PI.toFloat()).toInt()

            val groundY = WorldMap.getRampHeightAt(playerPos.x, playerPos.z)
            if (nextStepCount > prevStepCount && playerPos.y <= groundY + 0.12f) {
                val surfaceType = when {
                    playerPos.z > 308f && playerPos.x in -210f..-30f -> 3 // Timber Harbor Pier
                    WorldMap.isRoadAt(playerPos.x, playerPos.z) -> 0 // Asphalt avenue
                    WorldMap.getDistrictAt(playerPos) == DistrictId.DESERT_SPEEDWAY -> 2 // Desert sand
                    else -> 1 // Park grass / sidewalk turf
                }
                onFootstepAudio?.invoke(surfaceType, inputState.sprint)
            }
        } else {
            playerMoveSpeed = 0f
        }

        val groundY = WorldMap.getRampHeightAt(playerPos.x, playerPos.z)
        playerVelY -= 21f * dt
        var nextY = playerPos.y + playerVelY * dt
        if (nextY <= groundY) {
            if (playerVelY < -4.5f) {
                onFootstepAudio?.invoke(if (WorldMap.isRoadAt(playerPos.x, playerPos.z)) 0 else 1, true)
            }
            nextY = groundY
            playerVelY = 0f
        }
        playerPos = playerPos.copy(y = nextY)
    }

    fun jump() {
        synchronized(lock) {
            if (controlMode == GameControlMode.ON_FOOT) {
                val groundY = WorldMap.getRampHeightAt(playerPos.x, playerPos.z)
                if (playerPos.y <= groundY + 0.08f) {
                    playerVelY = 8.4f
                }
            }
        }
    }

    fun fireWeapon() {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (controlMode != GameControlMode.ON_FOOT) return
            if (now - lastFireTimeMs < equippedWeapon.fireRateMs) return
            lastFireTimeMs = now

            val yawRad = Math.toRadians(playerYawDeg.toDouble()).toFloat()
            val dir = Vec3(sin(yawRad), 0f, cos(yawRad))
            val origin = playerPos + Vec3(0f, 1.35f, 0f)
            var hitPoint = origin + dir * equippedWeapon.range

            // Check NPCs along fire cone
            var bestNpc: NpcActor? = null
            var bestDist = equippedWeapon.range
            for (npc in npcs) {
                if (npc.blackboard.health <= 0f) continue
                val toNpc = npc.pos - playerPos
                val dist = toNpc.lengthXZ()
                if (dist > bestDist || dist < 0.2f) continue
                val dot = (toNpc.x * dir.x + toNpc.z * dir.z) / dist
                if (dot > 0.88f) {
                    bestDist = dist
                    bestNpc = npc
                }
            }

            // Check explosive barrels
            var hitBarrel: InteractiveProp? = null
            for (prop in props) {
                if (prop.isDestroyed || prop.type != InteractivePropType.EXPLOSIVE_BARREL) continue
                val toProp = prop.pos - playerPos
                val dist = toProp.lengthXZ()
                if (dist > bestDist || dist < 0.2f) continue
                val dot = (toProp.x * dir.x + toProp.z * dir.z) / dist
                if (dot > 0.90f) {
                    bestDist = dist
                    hitBarrel = prop
                    bestNpc = null
                }
            }

            if (hitBarrel != null) {
                hitPoint = hitBarrel.pos + Vec3(0f, 0.7f, 0f)
                detonateBarrel(hitBarrel)
            } else if (bestNpc != null) {
                hitPoint = bestNpc.pos + Vec3(0f, 1.2f, 0f)
                bestNpc.blackboard.health -= equippedWeapon.damage
                bestNpc.blackboard.alertLevel = 1f
                bestNpc.blackboard.lastThreatPos = playerPos
                bestNpc.blackboard.threatMemoryTimer = 14f
                bestNpc.blackboard.isHostileToPlayer = bestNpc.archetype.canFight
                if (!bestNpc.archetype.canFight) {
                    wantedLevel = (wantedLevel + 1).coerceAtMost(5)
                    wantedDecayTimer = 0f
                }
                if (bestNpc.blackboard.health <= 0f) {
                    val reward = if (bestNpc.archetype == NpcArchetype.STORY_BOSS) 1500 else 250
                    cash += reward
                    score += reward
                    statusBanner = "${bestNpc.archetype.displayName} neutralized! +$$reward"
                    statusBannerTimer = 2.6f
                }
                spawnBurst(hitPoint, 8, 1f, 0.2f, 0.25f)
            }

            if (equippedWeapon != WeaponType.FISTS) {
                val (r, g, b) = equippedWeapon.colorRgb
                tracers.add(TracerBeam(origin, hitPoint, 0.11f, r, g, b))
                alertNearbyNpcs(playerPos, 35f)
            }
            onWeaponAudio?.invoke(equippedWeapon)
            onHapticPulse?.invoke()
        }
    }

    private fun detonateBarrel(barrel: InteractiveProp) {
        barrel.isDestroyed = true
        barrel.respawnTimer = 25f
        spawnBurst(barrel.pos + Vec3(0f, 0.8f, 0f), 26, 1f, 0.48f, 0.08f)
        score += 150
        wantedLevel = (wantedLevel + 1).coerceAtMost(5)
        wantedDecayTimer = 0f
        onExplosionAudio?.invoke()
        onHapticPulse?.invoke()
        // Splash damage to nearby NPCs
        for (npc in npcs) {
            if (npc.blackboard.health > 0f && (npc.pos - barrel.pos).lengthXZ() < 9.5f) {
                npc.blackboard.health -= 85f
                npc.blackboard.alertLevel = 1f
                npc.blackboard.lastThreatPos = barrel.pos
                npc.blackboard.threatMemoryTimer = 15f
                if (npc.blackboard.health <= 0f) {
                    cash += 300
                    score += 300
                }
            }
        }
        statusBanner = "FUEL BARREL DETONATED! +150 PTS"
        statusBannerTimer = 2.2f
    }

    private fun alertNearbyNpcs(pos: Vec3, radius: Float) {
        for (npc in npcs) {
            if ((npc.pos - pos).lengthXZ() < radius) {
                npc.blackboard.alertLevel = maxOf(npc.blackboard.alertLevel, 0.75f)
                npc.blackboard.lastThreatPos = pos
                npc.blackboard.threatMemoryTimer = 10f
            }
        }
    }

    private fun stepProps(dt: Float) {
        val playerRadius = if (controlMode == GameControlMode.DRIVING) 2.1f else 0.9f
        for (prop in props) {
            if (prop.isDestroyed) {
                prop.respawnTimer -= dt
                if (prop.respawnTimer <= 0f) prop.isDestroyed = false
                continue
            }
            val dist = (prop.pos - playerPos).lengthXZ()
            if (dist < playerRadius + 0.6f) {
                when (prop.type) {
                    InteractivePropType.EXPLOSIVE_BARREL -> {
                        if (controlMode == GameControlMode.DRIVING && activeVehicle.speedKmh > 25f) {
                            detonateBarrel(prop)
                        }
                    }
                    InteractivePropType.LOOT_CRATE -> {
                        prop.isDestroyed = true
                        prop.respawnTimer = 45f
                        cratesLootedCount++
                        cash += 450
                        score += 200
                        armor = (armor + 25f).coerceAtMost(maxArmor)
                        statusBanner = "CRATE LOOTED: +$450 & +25 ARMOR"
                        statusBannerTimer = 2.6f
                        onPickupAudio?.invoke()
                    }
                    InteractivePropType.TRAFFIC_CONE -> {
                        if (controlMode == GameControlMode.DRIVING) {
                            prop.isDestroyed = true
                            prop.respawnTimer = 18f
                            score += 25
                            spawnBurst(prop.pos + Vec3(0f, 0.4f, 0f), 6, 1f, 0.5f, 0.05f)
                        }
                    }
                }
            }
        }
    }

    fun toggleVehicle(): Boolean {
        synchronized(lock) {
            if (controlMode == GameControlMode.DRIVING) {
                controlMode = GameControlMode.ON_FOOT
                inputState = PlayerInputState()
                val yawRad = Math.toRadians(activeVehicle.yawDeg.toDouble()).toFloat()
                playerPos = activeVehicle.pos + Vec3(-cos(yawRad) * 2.4f, 0f, sin(yawRad) * 2.4f)
                return true
            } else {
                val nearest = findNearestVehicle(6.5f) ?: return false
                activeVehicle = nearest
                inputState = PlayerInputState()
                controlMode = GameControlMode.DRIVING
                return true
            }
        }
    }

    fun findNearestVehicle(maxDist: Float): VehiclePhysicsController? {
        var best: VehiclePhysicsController? = null
        var bestD = maxDist
        val allCars = listOf(playerCar) + trafficCars
        for (car in allCars) {
            val d = (car.pos - playerPos).lengthXZ()
            if (d < bestD) {
                bestD = d
                best = car
            }
        }
        return best
    }

    fun findNearestTalkableNpc(maxDist: Float = 5.5f): NpcActor? {
        var best: NpcActor? = null
        var bestD = maxDist
        for (npc in npcs) {
            if (npc.dialogueTreeId != null && npc.blackboard.health > 0f) {
                val d = (npc.pos - playerPos).lengthXZ()
                if (d < bestD) {
                    bestD = d
                    best = npc
                }
            }
        }
        return best
    }

    fun findNearestGarage(maxDist: Float = 9.5f): GarageStation? {
        return WorldMap.carShops.firstOrNull { (it.pos - playerPos).lengthXZ() <= maxDist }
    }

    fun findNearestCarShop(maxDist: Float = 9.5f): GarageStation? {
        return WorldMap.carShops.firstOrNull { (it.pos - playerPos).lengthXZ() <= maxDist }
    }

    fun findNearestWeaponShop(maxDist: Float = 9.5f): ShopStation? {
        return WorldMap.weaponShops.firstOrNull { (it.pos - playerPos).lengthXZ() <= maxDist }
    }

    fun cycleActiveMission() {
        synchronized(lock) {
            val available = DialogueRepository.storyMissions.filter { it.id !in completedMissionIds }
            if (available.isEmpty()) return
            val curIdx = available.indexOfFirst { it.id == activeMission?.id }
            val next = available[(curIdx + 1) % available.size]
            activeMission = next
            if (next.id == "mission_bank_robbery") {
                bankHeistStage = 0
                bankVaultProgress = 0f
                lastVaultNotifyStep = -1
            }
            statusBanner = "CONTRACT [${next.mapLetter}]: ${next.title}"
            statusBannerTimer = 3.0f
        }
    }

    private fun stepMissionDynamics(dt: Float) {
        // Auto-activate uncompleted mission if player approaches its starting marker (unless vault drill/escape is active)
        val isMidHeist = activeMission?.id == "mission_bank_robbery" && bankHeistStage >= 1
        if (!isMidHeist) {
            for (m in DialogueRepository.storyMissions) {
                if (m.id in completedMissionIds) continue
                if (activeMission?.id != m.id && (playerPos - m.targetPos).lengthXZ() < 11.5f) {
                    activeMission = m
                    statusBanner = "CONTRACT [${m.mapLetter}]: ${m.title}"
                    statusBannerTimer = 2.8f
                    break
                }
            }
        }

        val current = activeMission ?: return
        if (current.id == "mission_armored_convoy") {
            val lead = convoyLeadCar
            activeMission = current.copy(targetPos = lead.pos)
            val dConvoy = (playerPos - lead.pos).lengthXZ()
            if (dConvoy < 22f) {
                for (cid in listOf("npc_convoy_0", "npc_convoy_1")) {
                    val guard = npcs.firstOrNull { it.id == cid }
                    if (guard != null && guard.blackboard.health > 0f && !guard.blackboard.isHostileToPlayer) {
                        guard.blackboard.isHostileToPlayer = true
                        guard.blackboard.alertLevel = 1f
                        guard.blackboard.lastThreatPos = playerPos
                    }
                }
            }
        }

        if (current.id == "mission_bank_robbery") {
            val distBank = (playerPos - WorldMap.bankLocation).lengthXZ()
            when (bankHeistStage) {
                0 -> {
                    if (distBank < 11.5f) {
                        bankHeistStage = 1
                        bankVaultProgress = 0f
                        lastVaultNotifyStep = -1
                        wantedLevel = maxOf(wantedLevel, 3)
                        wantedDecayTimer = 0f
                        for (gid in listOf("npc_bank_guard_0", "npc_bank_guard_1")) {
                            val guard = npcs.firstOrNull { it.id == gid }
                            if (guard != null && guard.blackboard.health > 0f) {
                                guard.blackboard.isHostileToPlayer = true
                                guard.blackboard.alertLevel = 1f
                                guard.blackboard.lastThreatPos = playerPos
                                guard.blackboard.threatMemoryTimer = 30f
                            }
                        }
                        statusBanner = "[B] BANK ALARM! HOLD AT VAULT TO DRILL!"
                        statusBannerTimer = 3.2f
                        onExplosionAudio?.invoke()
                        onHapticPulse?.invoke()
                    }
                }
                1 -> {
                    if (distBank < 13.5f) {
                        bankVaultProgress = (bankVaultProgress + dt / 4.2f).coerceAtMost(1f)
                        val stepPct = (bankVaultProgress * 4f).toInt()
                        if (stepPct > lastVaultNotifyStep && bankVaultProgress < 1f) {
                            lastVaultNotifyStep = stepPct
                            statusBanner = "[B] DRILLING PACIFIC VAULT: ${(bankVaultProgress * 100).toInt()}%"
                            statusBannerTimer = 1.6f
                        }
                        if (bankVaultProgress >= 1f) {
                            bankHeistStage = 2
                            wantedLevel = maxOf(wantedLevel, 4)
                            wantedDecayTimer = 0f
                            activeMission = current.copy(
                                description = "Vault breached! Escape 4-star heat to the Redwood Safehouse [B].",
                                targetDistrict = DistrictId.REDWOOD,
                                targetPos = WorldMap.safehouseLocation
                            )
                            statusBanner = "[B] $12,000 VAULT CASH! ESCAPE TO SAFEHOUSE!"
                            statusBannerTimer = 4.2f
                            onPickupAudio?.invoke()
                            onHapticPulse?.invoke()
                        }
                    } else {
                        statusBanner = "[B] RETURN TO BANK VAULT TO FINISH DRILLING!"
                        statusBannerTimer = 1.5f
                    }
                }
            }
        }
    }

    private fun checkMissionCompletion() {
        val mission = activeMission ?: return
        val dist = (playerPos - mission.targetPos).lengthXZ()
        val completed = when (mission.id) {
            "mission_harbor_run" -> dist < 12f
            "mission_bank_robbery" -> bankHeistStage == 2 && (playerPos - WorldMap.safehouseLocation).lengthXZ() < 13.5f
            "mission_armored_convoy" -> {
                val escortsCleared = npcs.count {
                    (it.id == "npc_convoy_0" || it.id == "npc_convoy_1") && it.blackboard.health <= 0f
                }
                val convoyStopped = (playerPos - convoyLeadCar.pos).lengthXZ() < 7.5f &&
                    controlMode == GameControlMode.DRIVING && activeVehicle.speedKmh >= 42f
                escortsCleared >= 2 || convoyStopped
            }
            "mission_hood_turf" -> {
                val hoodEnforcersCleared = npcs.count {
                    (it.id == "npc_enf_4" || it.id == "npc_enf_5") && it.blackboard.health <= 0f
                }
                hoodEnforcersCleared >= 2 || (dist < 14f && hoodEnforcersCleared >= 1)
            }
            "mission_sea_boardwalk" -> dist < 16f || (playerPos.z > 308f && cratesLootedCount >= 1)
            "mission_foundry_showdown" -> {
                val vance = npcs.firstOrNull { it.id == "npc_vance" }
                (vance != null && vance.blackboard.health <= 0f) || (dist < 10f && score >= 500)
            }
            "mission_speedway_record" -> dist < 18f && controlMode == GameControlMode.DRIVING && activeVehicle.speedKmh >= 135f
            "mission_outer_ring_escape" -> dist < 24f && controlMode == GameControlMode.DRIVING && activeVehicle.speedKmh >= 140f
            else -> false
        }
        if (completed) {
            if (mission.id == "mission_bank_robbery") {
                bankHeistStage = 0
                bankVaultProgress = 0f
                wantedLevel = 0
            }
            completedMissionIds.add(mission.id)
            cash += mission.rewardCash
            score += mission.rewardScore
            statusBanner = "[${mission.mapLetter}] HEIST CLEARED: ${mission.title} (+$${mission.rewardCash})"
            statusBannerTimer = 4.2f
            val finished = mission
            activeMission = DialogueRepository.storyMissions.firstOrNull { it.id !in completedMissionIds }
            onMissionCompleted?.invoke(finished)
        }
    }

    private fun applyDamageToPlayer(dmg: Float) {
        if (armor > 0f) {
            val absorbed = minOf(armor, dmg * 0.7f)
            armor -= absorbed
            health -= (dmg - absorbed)
        } else {
            health -= dmg
        }
        if (health <= 0f) {
            // Respawn at Downtown Medical Plaza keeping inventory & score
            health = maxHealth
            armor = 40f
            wantedLevel = 0
            controlMode = GameControlMode.ON_FOOT
            playerPos = Vec3(0f, 0f, -6f)
            playerCar.pos = Vec3(5.5f, 0f, 2f)
            playerCar.vel = Vec3()
            statusBanner = "RESPAWNED AT DOWNTOWN PLAZA — HEALTH RESTORED"
            statusBannerTimer = 3.5f
        }
    }

    private fun spawnParticle(pos: Vec3, vel: Vec3, life: Float, size: Float, r: Float, g: Float, b: Float) {
        particles.add(Particle3D(pos, vel, life, life, size, r, g, b))
    }

    private fun spawnBurst(origin: Vec3, count: Int, r: Float, g: Float, b: Float) {
        val allowed = minOf(count, (graphicsQuality.maxParticles - particles.size).coerceAtLeast(0))
        for (i in 0 until allowed) {
            val ang = (i.toFloat() / maxOf(1, allowed)) * 6.28f
            val spd = 3f + (i % 4) * 2.2f
            spawnParticle(
                origin,
                Vec3(cos(ang) * spd, 4f + (i % 3) * 2.5f, sin(ang) * spd),
                0.55f,
                0.35f + (i % 2) * 0.25f,
                r, g, b
            )
        }
    }

    fun getHudSnapshot(fps: Int): HudSnapshot {
        synchronized(lock) {
            val district = WorldMap.getDistrictAt(playerPos)
            val nearNpc = if (controlMode == GameControlMode.ON_FOOT) findNearestTalkableNpc() else null
            val nearCar = if (controlMode == GameControlMode.ON_FOOT) findNearestVehicle(6.5f) else null
            val nearWeaponShop = findNearestWeaponShop()
            val nearCarShop = findNearestCarShop()
            val prompt = when {
                nearWeaponShop != null -> "Enter ${nearWeaponShop.name}"
                nearCarShop != null -> "Enter ${nearCarShop.name}"
                nearNpc != null -> "Talk: ${nearNpc.archetype.displayName}"
                else -> null
            }

            val blips = mutableListOf<RadarBlip>()
            blips.add(RadarBlip(playerCar.pos.x, playerCar.pos.z, BlipType.VEHICLE, "Your Ride"))
            for (ws in WorldMap.weaponShops) {
                blips.add(RadarBlip(ws.pos.x, ws.pos.z, BlipType.WEAPON_SHOP, ws.name, letter = "W"))
            }
            for (cs in WorldMap.carShops) {
                blips.add(RadarBlip(cs.pos.x, cs.pos.z, BlipType.CAR_SHOP, cs.name, letter = "C"))
            }
            for (m in DialogueRepository.storyMissions) {
                if (m.id in completedMissionIds) continue
                val pos = if (m.id == activeMission?.id) activeMission!!.targetPos else m.targetPos
                val blipType = if (m.id == "mission_bank_robbery") BlipType.BANK else BlipType.MISSION
                blips.add(RadarBlip(pos.x, pos.z, blipType, m.title, letter = m.mapLetter))
            }
            for (npc in npcs) {
                if (npc.blackboard.health <= 0f) continue
                val type = when {
                    npc.archetype.isStoryNpc -> BlipType.STORY_NPC
                    npc.blackboard.isHostileToPlayer || npc.archetype.canFight -> BlipType.ENEMY
                    else -> BlipType.CIVILIAN
                }
                blips.add(RadarBlip(npc.pos.x, npc.pos.z, type, npc.archetype.displayName))
            }

            val kmh = if (controlMode == GameControlMode.DRIVING) activeVehicle.speedKmh.toInt() else 0

            return HudSnapshot(
                controlMode = controlMode,
                district = district,
                health = health,
                maxHealth = maxHealth,
                armor = armor,
                maxArmor = maxArmor,
                cash = cash,
                score = score,
                wantedLevel = wantedLevel,
                speedKmh = kmh,
                rpmNormalized = if (controlMode == GameControlMode.DRIVING) activeVehicle.engineRpm else 0f,
                nitroNormalized = activeVehicle.nitroCharge,
                isDrifting = controlMode == GameControlMode.DRIVING && activeVehicle.isDrifting,
                isAirborne = controlMode == GameControlMode.DRIVING && activeVehicle.isAirborne,
                equippedWeapon = equippedWeapon,
                timeOfDayHours = timeOfDayHours,
                fps = fps,
                playerPos = playerPos,
                playerYaw = playerYawDeg,
                nearbyInteractPrompt = prompt,
                nearbyEnterVehiclePrompt = nearCar != null,
                nearbyNpcId = nearNpc?.id,
                nearbyGarage = nearCarShop != null,
                nearbyWeaponShop = nearWeaponShop != null,
                nearbyCarShop = nearCarShop != null,
                activeMission = activeMission,
                completedMissionsCount = completedMissionIds.size,
                topSpeedReachedKmh = topSpeedReachedKmh,
                totalStuntScore = totalStuntScore,
                radarBlips = blips,
                statusBanner = statusBanner
            )
        }
    }

    private fun createWorldNpcs(): MutableList<NpcActor> {
        val list = mutableListOf<NpcActor>()

        // Story NPC 1: Marcus 'The Broker' (Downtown Plaza)
        list.add(
            NpcActor(
                id = "npc_marcus",
                archetype = NpcArchetype.STORY_BROKER,
                dialogueTreeId = "dlg_marcus",
                outfitIndex = 1,
                initialPos = Vec3(-6f, 0f, 8f),
                blackboard = Blackboard().apply {
                    homePos = Vec3(-12f, 0f, 14f)
                    workPos = Vec3(-6f, 0f, 8f)
                    eveningPos = Vec3(0f, 0f, 12f)
                    patrolWaypoints = listOf(Vec3(-6f, 0f, 8f), Vec3(4f, 0f, 8f))
                },
                behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.STORY_BROKER)
            )
        )

        // Story NPC 2: Elena 'Viper' (Harbor Docks Garage)
        list.add(
            NpcActor(
                id = "npc_elena",
                archetype = NpcArchetype.STORY_MECHANIC,
                dialogueTreeId = "dlg_elena",
                outfitIndex = 2,
                initialPos = Vec3(-134f, 0f, 138f),
                blackboard = Blackboard().apply {
                    homePos = Vec3(-148f, 0f, 148f)
                    workPos = Vec3(-134f, 0f, 138f)
                    eveningPos = Vec3(-128f, 0f, 132f)
                    patrolWaypoints = listOf(Vec3(-134f, 0f, 138f), Vec3(-142f, 0f, 134f))
                },
                behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.STORY_MECHANIC)
            )
        )

        // Story NPC 3: Sgt. Vance (Foundry Boss)
        list.add(
            NpcActor(
                id = "npc_vance",
                archetype = NpcArchetype.STORY_BOSS,
                dialogueTreeId = "dlg_vance",
                outfitIndex = 3,
                initialPos = Vec3(145f, 0f, 145f),
                blackboard = Blackboard().apply {
                    maxHealth = 260f
                    health = 260f
                    homePos = Vec3(145f, 0f, 145f)
                    workPos = Vec3(140f, 0f, 135f)
                    eveningPos = Vec3(150f, 0f, 145f)
                    patrolWaypoints = listOf(Vec3(135f, 0f, 145f), Vec3(155f, 0f, 145f), Vec3(145f, 0f, 160f))
                },
                behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.STORY_BOSS)
            )
        )

        // Story NPC 4: Kai 'Whisper' (Redwood Border)
        list.add(
            NpcActor(
                id = "npc_kai",
                archetype = NpcArchetype.INFORMANT,
                dialogueTreeId = "dlg_kai",
                outfitIndex = 4,
                initialPos = Vec3(-32f, 0f, -26f),
                blackboard = Blackboard().apply {
                    homePos = Vec3(-45f, 0f, -35f)
                    workPos = Vec3(-32f, 0f, -26f)
                    eveningPos = Vec3(-22f, 0f, -18f)
                },
                behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.INFORMANT)
            )
        )

        // Syndicate Enforcers patrolling Foundry, Docks & West Side Crimson Hoods
        val enforcerSpawns = listOf(
            Vec3(125f, 0f, 125f), Vec3(158f, 0f, 132f),
            Vec3(-118f, 0f, 118f), Vec3(36f, 0f, 44f),
            Vec3(-76f, 0f, 52f), Vec3(-68f, 0f, 68f) // West Side Hood enforcers for Crimson Hood Turf War
        )
        enforcerSpawns.forEachIndexed { idx, p ->
            list.add(
                NpcActor(
                    id = "npc_enf_$idx",
                    archetype = NpcArchetype.SYNDICATE_ENFORCER,
                    dialogueTreeId = null,
                    outfitIndex = 3,
                    initialPos = p,
                    blackboard = Blackboard().apply {
                        maxHealth = 110f
                        health = 110f
                        isHostileToPlayer = idx < 2 || idx >= 4
                        homePos = p
                        workPos = p + Vec3(10f, 0f, 0f)
                        eveningPos = p + Vec3(0f, 0f, 10f)
                        patrolWaypoints = listOf(p, p + Vec3(14f, 0f, 0f), p + Vec3(14f, 0f, 14f))
                    },
                    behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.SYNDICATE_ENFORCER)
                )
            )
        }

        // Pacific Reserve Bank Security Guards (alert when Bank Robbery begins)
        listOf(Vec3(35f, 0f, 36f), Vec3(45f, 0f, 36f)).forEachIndexed { idx, p ->
            list.add(
                NpcActor(
                    id = "npc_bank_guard_$idx",
                    archetype = NpcArchetype.SYNDICATE_ENFORCER,
                    dialogueTreeId = null,
                    outfitIndex = 3,
                    initialPos = p,
                    blackboard = Blackboard().apply {
                        maxHealth = 135f
                        health = 135f
                        isHostileToPlayer = false
                        homePos = p
                        workPos = p + Vec3(0f, 0f, 2f)
                        eveningPos = p
                        patrolWaypoints = listOf(p, p + Vec3(3f, 0f, 0f))
                    },
                    behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.SYNDICATE_ENFORCER)
                )
            )
        }

        // Armored Convoy Escorts in Foundry
        listOf(Vec3(120f, 0f, 54f), Vec3(124f, 0f, 64f)).forEachIndexed { idx, p ->
            list.add(
                NpcActor(
                    id = "npc_convoy_$idx",
                    archetype = NpcArchetype.SYNDICATE_ENFORCER,
                    dialogueTreeId = null,
                    outfitIndex = 3,
                    initialPos = p,
                    blackboard = Blackboard().apply {
                        maxHealth = 140f
                        health = 140f
                        isHostileToPlayer = false
                        homePos = p
                        workPos = p + Vec3(0f, 0f, -12f)
                        eveningPos = p + Vec3(8f, 0f, 0f)
                        patrolWaypoints = listOf(p, p + Vec3(0f, 0f, -18f), p + Vec3(12f, 0f, -18f))
                    },
                    behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.SYNDICATE_ENFORCER)
                )
            )
        }

        // Dense lively City Civilians patrolling sidewalks & plazas across Downtown, Hoods, Harbor Sea Boardwalk, Redwood & Speedway
        val civSpawns = listOf(
            // Downtown Plaza & Boulevard sidewalks (~±8.5m off 60m street centers)
            Vec3(-16f, 0f, 8.6f), Vec3(-14f, 0f, 9.8f),
            Vec3(18f, 0f, 8.8f), Vec3(19.5f, 0f, 10.2f),
            Vec3(-24f, 0f, -8.8f), Vec3(12f, 0f, -9.4f),
            Vec3(-28f, 0f, 51.2f), Vec3(32f, 0f, 51.4f),
            Vec3(-51.2f, 0f, -18f), Vec3(51.2f, 0f, 18f),
            Vec3(-8.8f, 0f, -42f), Vec3(8.8f, 0f, 44f),
            // West & East Neighborhood Hood sidewalks
            Vec3(-68.8f, 0f, 40f), Vec3(-68.6f, 0f, 43f),
            Vec3(-51.4f, 0f, 68.8f), Vec3(68.8f, 0f, 46f),
            Vec3(68.8f, 0f, 72f), Vec3(-98f, 0f, 51.2f),
            // Harbor Boardwalk, Docks & Ocean Sea Piers
            Vec3(-111.2f, 0f, 96f), Vec3(-128.8f, 0f, 124f),
            Vec3(-146f, 0f, 111.2f), Vec3(-156f, 0f, 146f),
            Vec3(-180f, 0f, 312f), Vec3(-120f, 0f, 322f),
            Vec3(-60f, 0f, 316f), Vec3(-224f, 0f, 198f),
            // Redwood Heights & Desert Speedway & Outer Ring sidewalks
            Vec3(-111.2f, 0f, -110f), Vec3(-128.8f, 0f, -125f),
            Vec3(-188.8f, 0f, -148f), Vec3(-231.2f, 0f, -184f),
            Vec3(111.2f, 0f, -115f), Vec3(128.8f, 0f, -140f),
            Vec3(188.8f, 0f, -172f), Vec3(231.2f, 0f, -210f),
            Vec3(128.8f, 0f, 96f), Vec3(188.8f, 0f, 148f)
        )
        val civRigs = listOf(5, 6, 7, 8, 10, 7)
        civSpawns.forEachIndexed { idx, p ->
            val stride = 12f + (idx % 3) * 5f
            val alongX = (idx % 2 == 0)
            val wp2 = if (alongX) p + Vec3(stride, 0f, 0f) else p + Vec3(0f, 0f, stride)
            val wp3 = if (alongX) p + Vec3(stride * 0.5f, 0f, 1.5f) else p + Vec3(1.5f, 0f, stride * 0.5f)
            list.add(
                NpcActor(
                    id = "npc_civ_$idx",
                    archetype = NpcArchetype.CIVILIAN,
                    dialogueTreeId = null,
                    outfitIndex = civRigs[idx % civRigs.size], // Realistic outfits + hooded street locals (7, 8, 10)
                    initialPos = p,
                    blackboard = Blackboard().apply {
                        homePos = p
                        workPos = wp2
                        eveningPos = wp3
                        patrolWaypoints = listOf(p, wp2, wp3)
                    },
                    behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.CIVILIAN)
                )
            )
        }

        return list
    }
}
