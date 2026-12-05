package com.example

import com.example.ai.Blackboard
import com.example.ai.NpcActor
import com.example.ai.NpcAiState
import com.example.ai.NpcArchetype
import com.example.ai.NpcBrainFactory
import com.example.ai.SchedulePhase
import com.example.engine.WorldMap
import com.example.model.DistrictId
import com.example.model.Vec3
import com.example.vehicle.AeroModule
import com.example.vehicle.ChassisModule
import com.example.vehicle.EngineModule
import com.example.vehicle.TireModule
import com.example.vehicle.VehicleBuild
import com.example.vehicle.VehicleInput
import com.example.vehicle.VehiclePhysicsController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RevengeCityLogicTest {

    @Test
    fun modularCarParts_improveSpecsWhenUpgraded() {
        val stock = VehicleBuild().computeSpecs()
        val hyper = VehicleBuild(
            chassis = ChassisModule.APEX_SUPERCAR,
            engine = EngineModule.APEX_V12,
            tires = TireModule.SLICK_RACING,
            aero = AeroModule.DUAL_NITRO_WING
        ).computeSpecs()

        assertTrue(hyper.topSpeedKmh > stock.topSpeedKmh)
        assertTrue(hyper.accelerationRating > stock.accelerationRating)
        assertTrue(hyper.handlingRating > stock.handlingRating)
    }

    @Test
    fun vehiclePhysics_acceleratesSteersAndConsumesNitro() {
        val car = VehiclePhysicsController("test", Vec3(0f, 0f, 0f))
        val startNitro = car.nitroCharge
        repeat(40) {
            car.step(0.016f, VehicleInput(throttle = 1f, steer = 0.5f, nitro = true), emptyList())
        }
        assertTrue("Car should accelerate forward", car.speedKmh > 25f)
        assertTrue("Car should turn when steering", kotlin.math.abs(car.yawDeg) > 1f)
        assertTrue("Nitro should be consumed", car.nitroCharge < startNitro)
    }

    @Test
    fun npcBehaviorTree_handlesScheduleDialogueAndCombat() {
        val bb = Blackboard().apply {
            homePos = Vec3(0f, 0f, 0f)
            workPos = Vec3(20f, 0f, 0f)
            eveningPos = Vec3(0f, 0f, 20f)
            patrolWaypoints = listOf(Vec3(20f, 0f, 0f), Vec3(20f, 0f, 20f))
            timeOfDayHours = 19f
        }
        val enforcer = NpcActor(
            id = "test_enf",
            archetype = NpcArchetype.SYNDICATE_ENFORCER,
            dialogueTreeId = null,
            blackboard = bb,
            behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.SYNDICATE_ENFORCER),
            outfitIndex = 3,
            initialPos = Vec3(0f, 0f, 0f)
        )

        enforcer.update(0.016f, emptyList())
        assertEquals(SchedulePhase.EVENING_SOCIAL, bb.schedulePhase)

        // Trigger reactive combat
        bb.isHostileToPlayer = true
        bb.playerPos = Vec3(10f, 0f, 0f)
        bb.distanceToPlayer = 10f
        enforcer.update(0.016f, emptyList())
        assertEquals(NpcAiState.COMBAT_STRAFE, bb.currentState)
    }

    @Test
    fun worldMap_resolvesAllFiveDistricts() {
        assertEquals(DistrictId.DOWNTOWN, WorldMap.getDistrictAt(Vec3(0f, 0f, 0f)))
        assertEquals(DistrictId.HARBOR, WorldMap.getDistrictAt(Vec3(-140f, 0f, 140f)))
        assertEquals(DistrictId.FOUNDRY, WorldMap.getDistrictAt(Vec3(140f, 0f, 140f)))
        assertEquals(DistrictId.REDWOOD, WorldMap.getDistrictAt(Vec3(-140f, 0f, -140f)))
        assertEquals(DistrictId.DESERT_SPEEDWAY, WorldMap.getDistrictAt(Vec3(140f, 0f, -140f)))
    }

    @Test
    fun livingWorld_hasTreesNpcsAndDayNightCycle() {
        val trees = WorldMap.buildings.filter {
            it.archetype == com.example.engine.BuildingArchetype.TREE ||
                it.archetype == com.example.engine.BuildingArchetype.PALM_TREE
        }
        assertTrue("World should have abundant trees & palms", trees.size >= 25)
        assertTrue("World should have palm trees", trees.any { it.archetype == com.example.engine.BuildingArchetype.PALM_TREE })

        val sim = com.example.engine.CitySimulation()
        assertTrue("World should have expanded 900m+ footprint", WorldMap.WORLD_HALF_SIZE >= 450f)
        assertTrue("Outer ring highway should exist at 300m", WorldMap.isRoadAt(300f, 0f))
        assertTrue("World should have heavy traffic fleet (24+)", sim.trafficCars.size >= 24)
        assertTrue("World should have 35+ lively NPCs", sim.npcs.size >= 35)
        assertTrue(
            "World should contain neighborhood hoods",
            WorldMap.buildings.any {
                it.archetype == com.example.engine.BuildingArchetype.HOOD_CRIMSON ||
                    it.archetype == com.example.engine.BuildingArchetype.HOOD_CYAN
            }
        )
        assertTrue(
            "World should contain Harbor Sea piers",
            WorldMap.buildings.any { it.archetype == com.example.engine.BuildingArchetype.HARBOR_PIER }
        )
        val startHour = sim.timeOfDayHours
        sim.advanceTimeOfDay(6f)
        assertTrue("Day/night clock should advance cleanly", kotlin.math.abs(sim.timeOfDayHours - ((startHour + 6f) % 24f)) < 0.01f)
    }

    @Test
    fun charlesStory_hasEightLetteredMissionsAndHoodedOutfit() {
        val missions = com.example.ai.DialogueRepository.storyMissions
        assertEquals(8, missions.size)
        val letters = missions.map { it.mapLetter }.toSet()
        assertEquals("Every mission should have a unique letter code", 8, letters.size)
        assertTrue(letters.contains("B"))
        assertTrue(letters.contains("A"))
        val marcusLine = com.example.ai.DialogueRepository.trees["dlg_marcus"]?.nodes?.get("n1")?.line.orEmpty()
        assertTrue("Dialogue should address Charles", marcusLine.contains("Charles"))
        val beatLine = com.example.engine.CutsceneLibrary.openingIntro.beats[1].line
        assertTrue("Cutscene should address Charles", beatLine.contains("Charles"))
        assertTrue("Hooded outfit should be available", com.example.model.OutfitStyle.MIDNIGHT_HOODIE.hasHood)
    }

    @Test
    fun worldMap_containsBankAndSeparateWeaponCarShops() {
        assertTrue(WorldMap.weaponShops.size >= 2)
        assertTrue(WorldMap.carShops.size >= 3)
        assertTrue(WorldMap.buildings.any { it.archetype == com.example.engine.BuildingArchetype.BANK })
        assertTrue(WorldMap.buildings.any { it.archetype == com.example.engine.BuildingArchetype.WEAPON_SHOP })
        assertTrue(WorldMap.buildings.any { it.archetype == com.example.engine.BuildingArchetype.CAR_SHOP })
    }

    @Test
    fun bankRobbery_progressesThroughStagesAndRadarShowsLetters() {
        val sim = com.example.engine.CitySimulation()
        val snapInit = sim.getHudSnapshot(60)
        assertTrue(snapInit.radarBlips.any { it.letter == "B" })
        assertTrue(snapInit.radarBlips.any { it.letter == "W" })
        assertTrue(snapInit.radarBlips.any { it.letter == "C" })

        val bankMission = com.example.ai.DialogueRepository.storyMissions.first { it.id == "mission_bank_robbery" }
        sim.activeMission = bankMission
        val cashBefore = sim.cash

        // Walk into Pacific Reserve Bank entrance -> stage 1
        sim.playerPos = WorldMap.bankLocation
        sim.step(0.05f, 60)
        assertEquals(1, sim.bankHeistStage)
        assertTrue(sim.wantedLevel >= 3)

        // Drill vault for ~4.5 seconds -> stage 2 getaway
        repeat(100) {
            sim.step(0.05f, 60)
        }
        assertEquals(2, sim.bankHeistStage)

        // Escape to Redwood Safehouse -> mission completes
        sim.playerPos = WorldMap.safehouseLocation
        sim.step(0.05f, 60)
        assertTrue("Bank Robbery should award $12,000", sim.cash >= cashBefore + 12000)
        assertTrue("Bank Robbery should be marked completed", "mission_bank_robbery" in sim.completedMissionIds)
    }

    @Test
    fun vehiclePhysics_resolvesCarToCarCollision() {
        val carA = VehiclePhysicsController("a", Vec3(0f, 0f, 0f)).apply {
            vel = Vec3(0f, 0f, 12f)
        }
        val carB = VehiclePhysicsController("b", Vec3(0f, 0f, 2.2f)).apply {
            vel = Vec3(0f, 0f, -6f)
        }
        val impact = carA.resolveVehicleCollisions(listOf(carA, carB))
        assertTrue("Head-on car collision should report impact", impact > 0.2f)
        assertTrue("Cars should separate after collision", kotlin.math.abs(carB.pos.z - carA.pos.z) > 2.2f)
        assertTrue("Car A should bounce back", carA.vel.z < 12f)
    }

    @Test
    fun heavyTrafficFleet_containsTrucksPickupsSuvsAnd44PlusVehicles() {
        val sim = com.example.engine.CitySimulation()
        assertTrue("Heavy traffic fleet should have 44+ vehicles", sim.trafficCars.size >= 44)
        val chassisSet = sim.trafficCars.map { it.build.chassis }.toSet()
        assertTrue("Traffic should include Titan Trucks", ChassisModule.TITAN_TRUCK in chassisSet)
        assertTrue("Traffic should include Atlas Pickups", ChassisModule.ATLAS_PICKUP in chassisSet)
        assertTrue("Traffic should include Sentinel SUVs", ChassisModule.SENTINEL_SUV in chassisSet)
    }

    @Test
    fun trafficLaneNavigator_brakesForCarOrPedestrianAheadAndSteersInRightLane() {
        val (spawnPos, nav) = com.example.ai.TrafficLaneNavigator.snapTrafficSpawn(
            "t_test",
            Vec3(60f, 0f, -120f),
            0f
        )
        assertEquals("Northbound car on X=60 road should snap to right lane (-2.85m)", 57.15f, spawnPos.x, 0.05f)

        val ego = VehiclePhysicsController("t_test", spawnPos, initialYawDeg = 0f).apply {
            vel = Vec3(0f, 0f, 11f) // ~40 km/h
        }
        val blockerCar = VehiclePhysicsController("t_blk", Vec3(57.15f, 0f, spawnPos.z + 5.5f), initialYawDeg = 0f)
        val blockedInput = nav.computeInput(ego, 0.016f, listOf(ego, blockerCar), emptyList())
        assertTrue("Traffic AI should brake hard behind slow car ahead", blockedInput.brake > 0.5f && blockedInput.throttle == 0f)

        val pedAhead = Vec3(57.15f, 0f, spawnPos.z + 6.0f)
        val pedBrakeInput = nav.computeInput(ego, 0.016f, listOf(ego), listOf(pedAhead))
        assertTrue("Traffic AI should brake hard for pedestrian ahead", pedBrakeInput.brake > 0.5f && pedBrakeInput.throttle == 0f)
    }

    @Test
    fun npcAi_avoidsBlockingBuildingsAndDodgesOncomingVehicles() {
        val bb = Blackboard()
        val npc = NpcActor(
            id = "clever_npc",
            archetype = NpcArchetype.CIVILIAN,
            dialogueTreeId = null,
            blackboard = bb,
            behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.CIVILIAN),
            outfitIndex = 0,
            initialPos = Vec3(10f, 0f, 0f)
        )
        val blockingBuilding = com.example.engine.WorldBuilding(
            id = "blk_wall",
            pos = Vec3(10f, 0f, 5f),
            halfExtents = Vec3(3f, 5f, 2f),
            yawDeg = 0f,
            archetype = com.example.engine.BuildingArchetype.WAREHOUSE
        )
        repeat(45) {
            npc.moveToward(
                target = Vec3(10f, 0f, 20f),
                speed = 2.8f,
                dt = 0.03f,
                buildings = listOf(blockingBuilding)
            )
        }
        assertTrue("NPC should steer around obstacle and advance past Z=0", npc.pos.z > 0.8f)

        // Now test oncoming car curb dodge
        val ped = NpcActor(
            id = "dodge_npc",
            archetype = NpcArchetype.CIVILIAN,
            dialogueTreeId = null,
            blackboard = Blackboard(),
            behaviorTree = NpcBrainFactory.createBrain(NpcArchetype.CIVILIAN),
            outfitIndex = 1,
            initialPos = Vec3(0.4f, 0f, 10f)
        )
        val oncomingCar = Pair(Vec3(0f, 0f, 2f), Vec3(0f, 0f, 14f))
        repeat(20) {
            ped.moveToward(
                target = Vec3(0f, 0f, 30f),
                speed = 2.2f,
                dt = 0.03f,
                buildings = emptyList(),
                nearbyCarStates = listOf(oncomingCar)
            )
        }
        assertTrue("NPC should sidestep laterally off car's path", kotlin.math.abs(ped.pos.x) > 0.7f)
    }

    @Test
    fun gasHoldContinuousAcceleration_andToggleVehicleResetsInputs() {
        val sim = com.example.engine.CitySimulation()
        sim.playerPos = sim.playerCar.pos
        assertTrue("Charles should enter parked player car", sim.toggleVehicle())

        // Simulate holding GAS continuously across many frames
        sim.inputState = com.example.engine.PlayerInputState(throttle = 1f)
        repeat(80) {
            sim.step(0.016f, 60)
        }
        assertTrue("Holding GAS should continuously accelerate car", sim.activeVehicle.speedKmh > 45f)

        // Exiting vehicle clears stale held inputs
        assertTrue("Charles should exit vehicle cleanly", sim.toggleVehicle())
        assertEquals(0f, sim.inputState.throttle, 0.001f)
    }

    @Test
    fun audioEngine_musicDisabledByDefaultOutsideLoadingScreen() {
        val audio = com.example.engine.AudioEngine()
        assertEquals("Music must remain muted until Loading screen activates it", false, audio.isLoadingMusicActive)
        audio.release()
    }
}

