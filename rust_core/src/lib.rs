//! QuantumCore Native Rust Engine (`libquantum_core.so`)
//!
//! - Multi-core parallel Quantum Mechanics simulation via `rayon` + `num_complex::Complex64`
//! - Native Linux/Android `/sys/` and `/proc/` CPU, RAM, and thermal sensor telemetry readers
//! - JNI bindings for Android Jetpack Compose (`com.example.engine.QuantumNativeBridge`)

use jni::objects::{JClass, JObject, JString, JValue};
use jni::sys::{jboolean, jdouble, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use num_complex::Complex64;
use rayon::prelude::*;
use serde::Serialize;
use std::f64::consts::FRAC_1_SQRT_2;
use std::fs;
use std::path::Path;
use std::time::Instant;

// Gate bitmask flags mirrored in Kotlin QuantumGateConfig
const GATE_HADAMARD: i32 = 1 << 0;
const GATE_PAULI_X: i32 = 1 << 1;
const GATE_PAULI_Y: i32 = 1 << 2;
const GATE_PAULI_Z: i32 = 1 << 3;
const GATE_PHASE_SHIFT: i32 = 1 << 4;
const GATE_ENTANGLE_CNOT: i32 = 1 << 5;

/// Single-qubit state vector |ψ⟩ = α|0⟩ + β|1⟩
#[derive(Clone, Copy)]
struct QubitState {
    alpha: Complex64,
    beta: Complex64,
}

impl QubitState {
    #[inline(always)]
    fn from_seed(index: usize) -> Self {
        // Deterministic quasi-uniform polar angle θ ∈ [0, π] and azimuth λ ∈ [0, 2π]
        let theta = ((index.wrapping_mul(2654435761) & 0xFFFF) as f64 / 65535.0) * std::f64::consts::PI;
        let lambda = ((index.wrapping_mul(1597334677) & 0xFFFF) as f64 / 65535.0) * std::f64::consts::TAU;
        let half_theta = theta * 0.5;
        let alpha = Complex64::new(half_theta.cos(), 0.0);
        let sin_h = half_theta.sin();
        let beta = Complex64::new(sin_h * lambda.cos(), sin_h * lambda.sin());
        Self { alpha, beta }
    }

    #[inline(always)]
    fn apply_hadamard(self) -> Self {
        let new_alpha = (self.alpha + self.beta) * FRAC_1_SQRT_2;
        let new_beta = (self.alpha - self.beta) * FRAC_1_SQRT_2;
        Self {
            alpha: new_alpha,
            beta: new_beta,
        }
    }

    #[inline(always)]
    fn apply_pauli_x(self) -> Self {
        Self {
            alpha: self.beta,
            beta: self.alpha,
        }
    }

    #[inline(always)]
    fn apply_pauli_y(self) -> Self {
        // Y = [[0, -i], [i, 0]]
        let neg_i = Complex64::new(0.0, -1.0);
        let pos_i = Complex64::new(0.0, 1.0);
        Self {
            alpha: neg_i * self.beta,
            beta: pos_i * self.alpha,
        }
    }

    #[inline(always)]
    fn apply_pauli_z(self) -> Self {
        Self {
            alpha: self.alpha,
            beta: -self.beta,
        }
    }

    #[inline(always)]
    fn apply_phase_shift(self, phase_factor: Complex64) -> Self {
        Self {
            alpha: self.alpha,
            beta: self.beta * phase_factor,
        }
    }
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct QuantumBenchmarkOutput {
    states_simulated: u64,
    total_quantum_ops: u64,
    elapsed_ms: f64,
    mqops: f64,
    mean_prob_zero: f64,
    mean_prob_one: f64,
    mean_probability_norm: f64,
    interference_visibility: f64,
    entanglement_fidelity: f64,
    threads_used: usize,
    backend: String,
}

#[derive(Default)]
struct ChunkAccumulator {
    prob_zero_sum: f64,
    prob_one_sum: f64,
    norm_sum: f64,
    coherence_re_sum: f64,
    coherence_im_sum: f64,
    entanglement_sum: f64,
}

impl ChunkAccumulator {
    fn merge(mut self, other: Self) -> Self {
        self.prob_zero_sum += other.prob_zero_sum;
        self.prob_one_sum += other.prob_one_sum;
        self.norm_sum += other.norm_sum;
        self.coherence_re_sum += other.coherence_re_sum;
        self.coherence_im_sum += other.coherence_im_sum;
        self.entanglement_sum += other.entanglement_sum;
        self
    }
}

fn execute_quantum_simulation(
    state_count: usize,
    gate_mask: i32,
    phase_radians: f64,
) -> QuantumBenchmarkOutput {
    let clamped_states = state_count.clamp(100_000, 50_000_000);
    let phase_factor = Complex64::from_polar(1.0, phase_radians);

    let active_gate_count: u64 = [
        GATE_HADAMARD,
        GATE_PAULI_X,
        GATE_PAULI_Y,
        GATE_PAULI_Z,
        GATE_PHASE_SHIFT,
        GATE_ENTANGLE_CNOT,
    ]
    .iter()
    .filter(|&&flag| (gate_mask & flag) != 0)
    .count()
    .max(1) as u64;

    let run_h = (gate_mask & GATE_HADAMARD) != 0;
    let run_x = (gate_mask & GATE_PAULI_X) != 0;
    let run_y = (gate_mask & GATE_PAULI_Y) != 0;
    let run_z = (gate_mask & GATE_PAULI_Z) != 0;
    let run_phase = (gate_mask & GATE_PHASE_SHIFT) != 0;
    let run_entangle = (gate_mask & GATE_ENTANGLE_CNOT) != 0;

    let threads = rayon::current_num_threads();
    let chunk_size: usize = 16_384;
    let num_chunks = (clamped_states + chunk_size - 1) / chunk_size;

    let started = Instant::now();

    let totals = (0..num_chunks)
        .into_par_iter()
        .map(|chunk_idx| {
            let start = chunk_idx * chunk_size;
            let end = (start + chunk_size).min(clamped_states);
            let mut acc = ChunkAccumulator::default();

            // Process state pairs so optional 2-qubit CNOT entanglement operates directly on adjacent qubits
            let mut i = start;
            while i < end {
                let mut q0 = QubitState::from_seed(i);
                let mut q1 = QubitState::from_seed(i + 1);

                if run_h {
                    q0 = q0.apply_hadamard();
                    q1 = q1.apply_hadamard();
                }
                if run_x {
                    q0 = q0.apply_pauli_x();
                    q1 = q1.apply_pauli_x();
                }
                if run_y {
                    q0 = q0.apply_pauli_y();
                    q1 = q1.apply_pauli_y();
                }
                if run_z {
                    q0 = q0.apply_pauli_z();
                    q1 = q1.apply_pauli_z();
                }
                if run_phase {
                    q0 = q0.apply_phase_shift(phase_factor);
                    q1 = q1.apply_phase_shift(phase_factor);
                }

                // 2-qubit CNOT & Bell-state correlation
                let pair_entanglement = if run_entangle {
                    // Two-qubit amplitudes: |00>, |01>, |10>, |11>
                    let c00 = q0.alpha * q1.alpha;
                    let c01 = q0.alpha * q1.beta;
                    // CNOT flips target qubit when control is |1>: swap c10 <-> c11
                    let c10_after = q0.beta * q1.beta;
                    let c11_after = q0.beta * q1.alpha;

                    // Concurrence proxy C = 2 |c00*c11 - c01*c10|
                    let concurrence = (2.0 * (c00 * c11_after - c01 * c10_after).norm()).min(1.0);

                    // Reduced single-qubit marginals after CNOT interaction
                    let p0_q0 = c00.norm_sqr() + c01.norm_sqr();
                    let p1_q0 = c10_after.norm_sqr() + c11_after.norm_sqr();
                    let p0_q1 = c00.norm_sqr() + c10_after.norm_sqr();
                    let p1_q1 = c01.norm_sqr() + c11_after.norm_sqr();

                    acc.prob_zero_sum += p0_q0 + p0_q1;
                    acc.prob_one_sum += p1_q0 + p1_q1;
                    acc.norm_sum += (p0_q0 + p1_q0) + (p0_q1 + p1_q1);

                    let coh = (c00 * c11_after.conj()) + (c01 * c10_after.conj());
                    acc.coherence_re_sum += coh.re * 2.0;
                    acc.coherence_im_sum += coh.im * 2.0;
                    concurrence * 2.0
                } else {
                    let p0_a = q0.alpha.norm_sqr();
                    let p1_a = q0.beta.norm_sqr();
                    let p0_b = q1.alpha.norm_sqr();
                    let p1_b = q1.beta.norm_sqr();

                    acc.prob_zero_sum += p0_a + p0_b;
                    acc.prob_one_sum += p1_a + p1_b;
                    acc.norm_sum += (p0_a + p1_a) + (p0_b + p1_b);

                    let coh_a = q0.alpha * q0.beta.conj();
                    let coh_b = q1.alpha * q1.beta.conj();
                    acc.coherence_re_sum += coh_a.re + coh_b.re;
                    acc.coherence_im_sum += coh_a.im + coh_b.im;
                    0.0
                };

                acc.entanglement_sum += pair_entanglement;
                i += 2;
            }
            acc
        })
        .reduce(ChunkAccumulator::default, ChunkAccumulator::merge);

    let elapsed_secs = started.elapsed().as_secs_f64().max(1e-6);
    let elapsed_ms = elapsed_secs * 1_000.0;
    let total_quantum_ops = (clamped_states as u64) * active_gate_count;
    let mqops = (total_quantum_ops as f64) / (elapsed_secs * 1_000_000.0);

    let denom = clamped_states as f64;
    let mean_coh_re = totals.coherence_re_sum / denom;
    let mean_coh_im = totals.coherence_im_sum / denom;
    let interference_visibility = (2.0 * (mean_coh_re * mean_coh_re + mean_coh_im * mean_coh_im).sqrt()).min(1.0);

    QuantumBenchmarkOutput {
        states_simulated: clamped_states as u64,
        total_quantum_ops,
        elapsed_ms,
        mqops,
        mean_prob_zero: (totals.prob_zero_sum / denom).clamp(0.0, 1.0),
        mean_prob_one: (totals.prob_one_sum / denom).clamp(0.0, 1.0),
        mean_probability_norm: totals.norm_sum / denom,
        interference_visibility,
        entanglement_fidelity: (totals.entanglement_sum / denom).clamp(0.0, 1.0),
        threads_used: threads,
        backend: format!("Rust Rayon JNI ({} threads)", threads),
    }
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct NativeCpuCoreInfo {
    core_id: usize,
    cur_freq_khz: i64,
    max_freq_khz: i64,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct NativeSysfsSnapshot {
    cores: Vec<NativeCpuCoreInfo>,
    cpu_temp_celsius: Option<f64>,
    mem_total_kb: u64,
    mem_available_kb: u64,
}

fn read_u64_file(path: &str) -> Option<i64> {
    fs::read_to_string(path).ok()?.trim().parse::<i64>().ok()
}

fn read_sysfs_snapshot() -> NativeSysfsSnapshot {
    let mut cores = Vec::new();
    let mut core_id = 0usize;
    while core_id < 64 {
        let base = format!("/sys/devices/system/cpu/cpu{}", core_id);
        if !Path::new(&base).exists() {
            break;
        }
        let cur = read_u64_file(&format!("{}/cpufreq/scaling_cur_freq", base)).unwrap_or(-1);
        let max = read_u64_file(&format!("{}/cpufreq/cpuinfo_max_freq", base)).unwrap_or(-1);
        cores.push(NativeCpuCoreInfo {
            core_id,
            cur_freq_khz: cur,
            max_freq_khz: max,
        });
        core_id += 1;
    }

    // Read thermal zone temperature in Celsius
    let mut cpu_temp_celsius: Option<f64> = None;
    for zone in 0..32 {
        let temp_path = format!("/sys/class/thermal/thermal_zone{}/temp", zone);
        let type_path = format!("/sys/class/thermal/thermal_zone{}/type", zone);
        if let Some(raw_temp) = read_u64_file(&temp_path) {
            let zone_type = fs::read_to_string(&type_path)
                .unwrap_or_default()
                .to_lowercase();
            let c = if raw_temp > 1000 {
                raw_temp as f64 / 1000.0
            } else {
                raw_temp as f64
            };
            if c > 5.0 && c < 120.0 {
                if zone_type.contains("cpu") || zone_type.contains("soc") || zone_type.contains("tsens") {
                    cpu_temp_celsius = Some(c);
                    break;
                } else if cpu_temp_celsius.is_none() {
                    cpu_temp_celsius = Some(c);
                }
            }
        }
    }

    // Parse /proc/meminfo
    let mut mem_total_kb = 0u64;
    let mut mem_available_kb = 0u64;
    if let Ok(meminfo) = fs::read_to_string("/proc/meminfo") {
        for line in meminfo.lines() {
            if line.starts_with("MemTotal:") {
                mem_total_kb = line
                    .split_whitespace()
                    .nth(1)
                    .and_then(|s| s.parse::<u64>().ok())
                    .unwrap_or(0);
            } else if line.starts_with("MemAvailable:") {
                mem_available_kb = line
                    .split_whitespace()
                    .nth(1)
                    .and_then(|s| s.parse::<u64>().ok())
                    .unwrap_or(0);
            }
        }
    }

    NativeSysfsSnapshot {
        cores,
        cpu_temp_celsius,
        mem_total_kb,
        mem_available_kb,
    }
}

#[no_mangle]
pub extern "system" fn Java_com_example_engine_QuantumNativeBridge_nativeGetEngineBanner(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let banner = format!(
        "Rust 1.x + Rayon ({} threads) + num-complex 0.4",
        rayon::current_num_threads()
    );
    env.new_string(banner)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_example_engine_QuantumNativeBridge_nativeRunQuantumBenchmark(
    env: JNIEnv,
    _class: JClass,
    state_count: jlong,
    gate_mask: jint,
    phase_radians: jdouble,
) -> jstring {
    let result = execute_quantum_simulation(state_count.max(1) as usize, gate_mask, phase_radians);
    let json = serde_json::to_string(&result).unwrap_or_else(|_| "{}".to_string());
    env.new_string(json)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_example_engine_QuantumNativeBridge_nativeReadSysfsTelemetryJson(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let snapshot = read_sysfs_snapshot();
    let json = serde_json::to_string(&snapshot).unwrap_or_else(|_| "{}".to_string());
    env.new_string(json)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

/// Launches an installed Android package directly via JNI -> PackageManager -> Context.startActivity
#[no_mangle]
pub extern "system" fn Java_com_example_engine_QuantumNativeBridge_nativeLaunchAndroidPackage(
    mut env: JNIEnv,
    _class: JClass,
    context: JObject,
    package_name: JString,
) -> jboolean {
    let launch_result: Result<bool, jni::errors::Error> = (|| {
        let pm = env
            .call_method(
                &context,
                "getPackageManager",
                "()Landroid/content/pm/PackageManager;",
                &[],
            )?
            .l()?;
        if pm.is_null() {
            return Ok(false);
        }

        let launch_intent = env
            .call_method(
                &pm,
                "getLaunchIntentForPackage",
                "(Ljava/lang/String;)Landroid/content/Intent;",
                &[JValue::Object(package_name.as_ref())],
            )?
            .l()?;
        if launch_intent.is_null() {
            return Ok(false);
        }

        // FLAG_ACTIVITY_NEW_TASK = 0x10000000
        env.call_method(
            &launch_intent,
            "addFlags",
            "(I)Landroid/content/Intent;",
            &[JValue::Int(0x10000000)],
        )?;

        env.call_method(
            &context,
            "startActivity",
            "(Landroid/content/Intent;)V",
            &[JValue::Object(&launch_intent)],
        )?;
        Ok(true)
    })();

    if matches!(launch_result, Ok(true)) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}
