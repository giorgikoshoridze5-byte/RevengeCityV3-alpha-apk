package com.example.ai

import com.example.engine.WorldMap
import com.example.model.Vec3
import com.example.vehicle.ChassisModule
import com.example.vehicle.VehicleInput
import com.example.vehicle.VehiclePhysicsController
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Per-vehicle lane & intersection navigator keeping traffic cars on right-hand road lanes,
 * stopping cleanly for cars/pedestrians ahead, and making grid turns across the 60m city avenues.
 */
class TrafficLaneNavigator(
    var laneYawDeg: Float,
    var roadAxisCoord: Float,
    var turnCooldown: Float = 0f,
    private val cruiseSpeedFactor: Float = 0.42f
) {
    fun computeInput(
        car: VehiclePhysicsController,
        dt: Float,
        allCars: List<VehiclePhysicsController>,
        pedestrians: List<Vec3>
    ): VehicleInput {
        turnCooldown = (turnCooldown - dt).coerceAtLeast(0f)

        val yawRad = Math.toRadians(car.yawDeg.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)

        // 1. Check forward braking corridor against other cars and crossing pedestrians/Charles
        var obstacleSlowdown = 0f
        var hardStop = false
        for (other in allCars) {
            if (other === car) continue
            val dx = other.pos.x - car.pos.x
            val dz = other.pos.z - car.pos.z
            val dSq = dx * dx + dz * dz
            if (dSq > 324f) continue // > 18m
            val forwardDot = dx * fwdX + dz * fwdZ
            val sideDot = abs(dx * fwdZ - dz * fwdX)
            if (forwardDot in 0.8f..15.5f && sideDot < 2.75f) {
                if (forwardDot < 7.2f) {
                    hardStop = true
                    break
                } else {
                    val s = (1f - (forwardDot - 7.2f) / 8.3f).coerceIn(0f, 1f)
                    if (s > obstacleSlowdown) obstacleSlowdown = s
                }
            }
        }

        if (!hardStop) {
            for (ped in pedestrians) {
                val dx = ped.x - car.pos.x
                val dz = ped.z - car.pos.z
                val dSq = dx * dx + dz * dz
                if (dSq > 121f) continue // > 11m
                val forwardDot = dx * fwdX + dz * fwdZ
                val sideDot = abs(dx * fwdZ - dz * fwdX)
                if (forwardDot in 0.5f..9.5f && sideDot < 2.35f) {
                    hardStop = true
                    break
                }
            }
        }

        // 2. Snap & decide intersection turns at 60m boulevards and ±300m ring perimeter
        val normTargetYaw = ((laneYawDeg % 360f) + 360f) % 360f
        val targetRad = Math.toRadians(normTargetYaw.toDouble()).toFloat()
        val tfx = sin(targetRad)
        val tfz = cos(targetRad)
        val alongNS = abs(tfz) >= abs(tfx)

        if (turnCooldown <= 0f) {
            val travelCoord = if (alongNS) car.pos.z else car.pos.x
            val nearestGrid = (travelCoord / 60f).roundToInt() * 60f
            val distToCross = abs(travelCoord - nearestGrid)
            val movingPositive = if (alongNS) tfz > 0f else tfx > 0f
            val hitOuterLimit = (movingPositive && nearestGrid >= 300f) || (!movingPositive && nearestGrid <= -300f)

            if (distToCross < 3.6f && abs(nearestGrid) <= 300f) {
                val turnSeed = ((car.id.hashCode() * 31) + (nearestGrid.toInt() / 60) * 17 + (car.pos.x + car.pos.z).toInt())
                val shouldTurn = hitOuterLimit || (abs(turnSeed) % 4 == 0)
                if (shouldTurn) {
                    val turnRight = if (hitOuterLimit) {
                        // Turn inward toward city center when hitting ring corner
                        if (alongNS) (if ((roadAxisCoord > 0f) == (tfz > 0f)) true else false)
                        else (if ((roadAxisCoord > 0f) == (tfx > 0f)) false else true)
                    } else {
                        (turnSeed and 1) == 0
                    }
                    var nextYaw = (normTargetYaw + (if (turnRight) -90f else 90f) + 360f) % 360f
                    // Extra guard: if next direction would still exit ±300 perimeter, flip 180° onto opposite lane
                    val nextRad = Math.toRadians(nextYaw.toDouble()).toFloat()
                    val nfx = sin(nextRad)
                    val nfz = cos(nextRad)
                    val projCoord = (if (abs(nfz) >= abs(nfx)) car.pos.z else car.pos.x)
                    val exitsBound = (if (abs(nfz) >= abs(nfx)) (projCoord > 280f && nfz > 0f) || (projCoord < -280f && nfz < 0f)
                    else (projCoord > 280f && nfx > 0f) || (projCoord < -280f && nfx < 0f))
                    if (exitsBound) {
                        nextYaw = (nextYaw + 180f) % 360f
                    }
                    laneYawDeg = nextYaw
                    roadAxisCoord = nearestGrid.coerceIn(-300f, 300f)
                    turnCooldown = 3.2f
                } else {
                    turnCooldown = 1.8f
                }
            }
        }

        // 3. Right-hand lane PD lateral + heading steering controller
        val laneOffset = 2.85f
        val finalYaw = ((laneYawDeg % 360f) + 360f) % 360f
        val finalRad = Math.toRadians(finalYaw.toDouble()).toFloat()
        val dfx = sin(finalRad)
        val dfz = cos(finalRad)

        val latErr: Float
        if (abs(dfz) >= abs(dfx)) {
            val targetX = roadAxisCoord + (if (dfz > 0f) -laneOffset else laneOffset)
            latErr = (targetX - car.pos.x) * (-dfz)
        } else {
            val targetZ = roadAxisCoord + (if (dfx > 0f) laneOffset else -laneOffset)
            latErr = (targetZ - car.pos.z) * dfx
        }

        var headingErr = (finalYaw - (((car.yawDeg % 360f) + 360f) % 360f))
        if (headingErr > 180f) headingErr -= 360f
        if (headingErr < -180f) headingErr += 360f

        val steer = ((-headingErr / 26f) + (latErr / 4.8f)).coerceIn(-1f, 1f)

        val isTurningCorner = abs(headingErr) > 20f
        val targetSpeedKmh = when {
            hardStop -> 0f
            isTurningCorner -> 24f
            car.build.chassis == ChassisModule.TITAN_TRUCK -> 38f * (1f - obstacleSlowdown * 0.7f)
            abs(roadAxisCoord) >= 295f -> 56f * (1f - obstacleSlowdown * 0.7f)
            else -> (44f + (cruiseSpeedFactor * 14f)) * (1f - obstacleSlowdown * 0.75f)
        }

        return when {
            hardStop -> VehicleInput(throttle = 0f, brake = 0.85f, steer = steer * 0.4f)
            car.speedKmh > targetSpeedKmh + 6f -> VehicleInput(throttle = 0f, brake = 0.42f, steer = steer)
            car.speedKmh < targetSpeedKmh -> VehicleInput(
                throttle = if (isTurningCorner) 0.24f else 0.34f,
                brake = 0f,
                steer = steer
            )
            else -> VehicleInput(throttle = 0.14f, brake = 0f, steer = steer)
        }
    }

    companion object {
        fun snapTrafficSpawn(id: String, pos: Vec3, yawDeg: Float): Pair<Vec3, TrafficLaneNavigator> {
            val normYaw = ((yawDeg % 360f) + 360f) % 360f
            val rad = Math.toRadians(normYaw.toDouble()).toFloat()
            val fx = sin(rad)
            val fz = cos(rad)
            val alongNS = abs(fz) >= abs(fx)
            val laneOffset = 2.85f
            return if (alongNS) {
                val roadX = ((pos.x / 60f).roundToInt() * 60f).coerceIn(-300f, 300f)
                val laneX = roadX + (if (fz > 0f) -laneOffset else laneOffset)
                Pair(Vec3(laneX, 0f, pos.z), TrafficLaneNavigator(normYaw, roadX, turnCooldown = 0.5f))
            } else {
                val roadZ = ((pos.z / 60f).roundToInt() * 60f).coerceIn(-300f, 300f)
                val laneZ = roadZ + (if (fx > 0f) laneOffset else -laneOffset)
                Pair(Vec3(pos.x, 0f, laneZ), TrafficLaneNavigator(normYaw, roadZ, turnCooldown = 0.5f))
            }
        }
    }
}
