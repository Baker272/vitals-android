package dev.baker272.vitals.data.healthconnect.audit

import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalBodyTemperatureRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.CyclingPedalingCadenceRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import kotlin.reflect.KClass

/**
 * One Health Connect record type the debug audit inspects.
 *
 * @property name stable display name used in both reports.
 * @property feature a [HealthConnectFeatures] constant that must be available before the type can be read, or null.
 */
data class AuditCandidate(val name: String, val type: KClass<out Record>, val feature: Int? = null) {
    /** The read permission for [type]. */
    val permission: String get() = HealthPermission.getReadPermission(type)
}

/**
 * Every record type a wearable, phone or scale could plausibly write. Reproductive health, nutrition and medical records are left
 * out on purpose: the watch does not record them and the audit should not ask for them.
 */
@OptIn(ExperimentalMindfulnessSessionApi::class)
val auditCandidates: List<AuditCandidate> =
    listOf(
        AuditCandidate("Steps", StepsRecord::class),
        AuditCandidate("StepsCadence", StepsCadenceRecord::class),
        AuditCandidate("Distance", DistanceRecord::class),
        AuditCandidate("FloorsClimbed", FloorsClimbedRecord::class),
        AuditCandidate("ElevationGained", ElevationGainedRecord::class),
        AuditCandidate("ActiveCaloriesBurned", ActiveCaloriesBurnedRecord::class),
        AuditCandidate("TotalCaloriesBurned", TotalCaloriesBurnedRecord::class),
        AuditCandidate("BasalMetabolicRate", BasalMetabolicRateRecord::class),
        AuditCandidate("ExerciseSession", ExerciseSessionRecord::class),
        AuditCandidate("Speed", SpeedRecord::class),
        AuditCandidate("Power", PowerRecord::class),
        AuditCandidate("CyclingPedalingCadence", CyclingPedalingCadenceRecord::class),
        AuditCandidate("HeartRate", HeartRateRecord::class),
        AuditCandidate("RestingHeartRate", RestingHeartRateRecord::class),
        AuditCandidate("HeartRateVariabilityRmssd", HeartRateVariabilityRmssdRecord::class),
        AuditCandidate("OxygenSaturation", OxygenSaturationRecord::class),
        AuditCandidate("RespiratoryRate", RespiratoryRateRecord::class),
        AuditCandidate("SkinTemperature", SkinTemperatureRecord::class, HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE),
        AuditCandidate("BodyTemperature", BodyTemperatureRecord::class),
        AuditCandidate("BasalBodyTemperature", BasalBodyTemperatureRecord::class),
        AuditCandidate("SleepSession", SleepSessionRecord::class),
        AuditCandidate("MindfulnessSession", MindfulnessSessionRecord::class, HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION),
        AuditCandidate("Weight", WeightRecord::class),
        AuditCandidate("Height", HeightRecord::class),
        AuditCandidate("BodyFat", BodyFatRecord::class),
        AuditCandidate("LeanBodyMass", LeanBodyMassRecord::class),
        AuditCandidate("BodyWaterMass", BodyWaterMassRecord::class),
        AuditCandidate("BoneMass", BoneMassRecord::class),
        AuditCandidate("Vo2Max", Vo2MaxRecord::class),
        AuditCandidate("BloodPressure", BloodPressureRecord::class),
        AuditCandidate("BloodGlucose", BloodGlucoseRecord::class),
        AuditCandidate("Hydration", HydrationRecord::class)
    )
