<p align="center">
  <img src="docs/assets/banner-logo.png" width="380" alt="Quantitative Digital Food Sensor"/>
</p>

<p align="center">
  <b>Platform:</b> Android (Kotlin / Java) &nbsp;&middot;&nbsp; <b>Inference:</b> TensorFlow Lite &nbsp;&middot;&nbsp; <b>Colorimetry:</b> CIE XYZ / Bradford D65
</p>

<p align="center">
  <a href="https://github.com/apqarinom1111/Quantitative_Digital_Food_Sensor"><img src="https://img.shields.io/badge/Platform-Android%20SDK-3DDC84?style=flat&logo=android&logoColor=white" alt="Android"/></a>
  <a href="https://www.tensorflow.org/lite"><img src="https://img.shields.io/badge/Inference-TensorFlow%20Lite-FF6F00?style=flat&logo=tensorflow&logoColor=white" alt="TFLite"/></a>
  <a href="https://opencv.org/"><img src="https://img.shields.io/badge/Vision-OpenCV-5C3EE8?style=flat&logo=opencv&logoColor=white" alt="OpenCV"/></a>
  <a href="https://en.wikipedia.org/wiki/Standard_illuminant#Illuminant_series_D"><img src="https://img.shields.io/badge/Calibration-Bradford%20D65-0b7285?style=flat" alt="Bradford D65"/></a>
  <a href="https://github.com/apqarinom1111/Quantitative_Digital_Food_Sensor/commits/master"><img src="https://img.shields.io/github/last-commit/apqarinom1111/Quantitative_Digital_Food_Sensor?color=blue" alt="Last Commit"/></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-2ea44f?style=flat" alt="License"/></a>
</p>

<p align="center">
  <b>Turn any smartphone camera into a laboratory-grade colorimetric pH sensor.</b>
  <br/>
  Transform natural anthocyanin indicators (red cabbage)—which typically offer only an imprecise visual color reference—into a calibrated, lighting-invariant Quantitative Digital Sensor for real-time food freshness detection.
</p>

<p align="center">
  <a href="#getting-started"><b>Get Started &rarr;</b></a> &nbsp;&middot;&nbsp; <a href="#system-architecture"><b>Architecture</b></a> &nbsp;&middot;&nbsp; <a href="#mathematical--colorimetric-formulation"><b>Colorimetric Math</b></a>
</p>

---

## Overview

Traditional smart-packaging freshness strips based on natural anthocyanins (such as red cabbage extract) rely on subjective human visual comparison and break down under varying ambient lighting. **Quantitative Digital Food Sensor** bridges analytical chemistry and mobile computer vision by combining **Bradford D65 Chromatic Adaptation** with an on-device **Calibrated TensorFlow Lite Model** to output exact numerical pH values directly from smartphone camera frames.

- **Illumination-Invariant Calibration.** Eliminates ambient lighting bias (warm indoor LEDs vs. natural daylight) by mapping raw camera RGB values into standard **CIE D65** illuminant space via the **Bradford Chromatic Adaptation Transform**.
- **Deterministic ROI Extraction.** Isolates the indicator strip region of interest (ROI), suppresses specular glare, and extracts perceptual color descriptors (`RGB`, `CIE L*a*b*`, `HSV`).
- **On-Device Edge AI.** Executes a calibrated `.tflite` regression model locally on Android with sub-50ms latency—zero cloud dependency, ideal for cold-chain logistics, retail inspection, and smart kitchens.

> [!NOTE]
> **Why Bradford D65?** Smartphone cameras apply Automatic White Balance (AWB) that shifts raw sensor RGB values across different environments. Without chromatic adaptation, identical pH states yield inconsistent readings. Applying the Bradford transform locks every capture to a standardized reference white point prior to TFLite inference.

<p align="center">
  <img src="docs/assets/pipeline-hero.png" alt="End-to-End Colorimetric & TFLite Inference Pipeline Architecture" width="900">
</p>
<p align="center">
  <em>End-to-end processing pipeline: Smartphone Camera Capture &rarr; ROI Segmentation &rarr; Bradford D65 Chromatic Adaptation &rarr; Calibrated TFLite pH Estimation.</em>
</p>

---

## System Architecture

```mermaid
flowchart LR
    A[Smartphone Camera<br/>YUV / RGB Frame] --> B[ROI Detection &<br/>Glare Filtering]
    B --> C[White Reference<br/>Sampling]
    C --> D[Bradford D65<br/>Chromatic Adaptation]
    D --> E[CIE L*a*b* Feature<br/>Extraction]
    E --> F[Calibrated TFLite<br/>pH Model]
    F --> G[Quantitative pH &<br/>Freshness Status]
```

| Pipeline Stage | Responsibility | Key Output |
|---|---|---|
| **1. Frame Acquisition** | Captures live camera frames via Android CameraX with locked exposure/focus | Raw `YUV_420_888` / `RGB` buffer |
| **2. ROI & Glare Filtering** | Crops the indicator patch and masks specular highlights | Clean pixel distribution |
| **3. White Reference Calibration** | Samples neutral background reference to estimate scene illuminant $(X_w^S, Y_w^S, Z_w^S)$ | Source white point vector |
| **4. Bradford D65 Transform** | Applies cone-response scaling to standardize colors to **CIE D65** | Illumination-invariant `XYZ` & `L*a*b*` |
| **5. TFLite Inference** | Runs the calibrated neural regressor on extracted chromaticity features | Continuous $\widehat{\text{pH}}$ value + freshness label |

---

## Mathematical & Colorimetric Formulation

<details>
<summary><b>Expand Mathematical Equations (sRGB Linearization, Bradford Matrix & pH Regression)</b></summary>

<br/>

### 1. sRGB to CIE 1931 XYZ Linearization
Gamma-encoded sRGB pixel intensities $C_{\text{srgb}} \in [0, 1]$ are first linearized before colorimetric transformation:

$$C_{\text{lin}} = \begin{cases} \dfrac{C_{\text{srgb}}}{12.92}, & C_{\text{srgb}} \le 0.04045 \\ \left(\dfrac{C_{\text{srgb}} + 0.055}{1.055}\right)^{2.4}, & C_{\text{srgb}} > 0.04045 \end{cases}$$

Linear RGB values are then projected into **CIE 1931 XYZ** tristimulus space:

$$\begin{bmatrix} X \\ Y \\ Z \end{bmatrix} = M_{\text{RGB}\to\text{XYZ}} \begin{bmatrix} R_{\text{lin}} \\ G_{\text{lin}} \\ B_{\text{lin}} \end{bmatrix}$$

### 2. Bradford Chromatic Adaptation (Source Illuminant $\to$ CIE D65)
To transform tristimulus values from the captured scene white point $(X_w^S, Y_w^S, Z_w^S)$ to the standard **CIE D65** daylight white point $(X_w^{D65}, Y_w^{D65}, Z_w^{D65})$, coordinates are mapped into the Bradford cone-response domain $(\rho, \gamma, \beta)$:

$$\begin{bmatrix} \rho \\ \gamma \\ \beta \end{bmatrix} = M_B \begin{bmatrix} X \\ Y \\ Z \end{bmatrix}, \quad M_B = \begin{bmatrix} 0.8951 & 0.2664 & -0.1614 \\ -0.7502 & 1.7135 & 0.0367 \\ 0.0389 & -0.0685 & 1.0296 \end{bmatrix}$$

Diagonal von Kries scaling is applied in cone space and inverted back to calibrated XYZ:

$$\begin{bmatrix} X_{D65} \\ Y_{D65} \\ Z_{D65} \end{bmatrix} = M_B^{-1} \begin{bmatrix} \rho_{D65}/\rho_S & 0 & 0 \\ 0 & \gamma_{D65}/\gamma_S & 0 \\ 0 & 0 & \beta_{D65}/\beta_S \end{bmatrix} M_B \begin{bmatrix} X \\ Y \\ Z \end{bmatrix}$$

### 3. Quantitative pH Estimation
Calibrated **CIE $L^*a^*b^*$** coordinates and chromaticity ratios are passed to the TFLite regressor $f_\theta$:

$$\widehat{\text{pH}} = f_\theta\left(L^*_{D65},\ a^*_{D65},\ b^*_{D65},\ \frac{a^*_{D65}}{b^*_{D65}}\right)$$

</details>

---

## Colorimetric Freshness Scale (Red Cabbage Anthocyanin)

| Measured pH Range | Dominant Chemical Species | Visual Shift | Food Freshness State |
|---|---|---|---|
| **2.0 – 4.5** | Flavylium cation | Deep Red / Pink | Fresh (Acidic foods / Dairy fermentation) |
| **5.0 – 6.8** | Carbinol pseudobase | Violet / Purple | Optimal Freshness (Meat / Poultry / Seafood) |
| **7.0 – 7.8** | Quinonoidal base | Blue / Slate | Early Spoilage (Volatile amines rising) |
| **8.0 – 11.0+** | Chalcone / Anionic | Cyan / Green-Yellow | Spoiled / Unsafe for Consumption |

---

## Project Structure

```text
Quantitative_Digital_Food_Sensor/
├── app/
│   └── src/main/
│       ├── assets/                  # Calibrated TFLite pH regression model (.tflite)
│       ├── java/.../                # CameraX pipeline, Bradford D65 math engine & UI
│       └── res/                     # Android XML/Compose layouts & calibration overlays
├── docs/
│   └── assets/                      # README banner, pipeline diagrams & app demo GIFs
├── gradle/                          # Gradle wrapper & version catalog
├── build.gradle.kts                 # Project-level Kotlin DSL build script
├── settings.gradle.kts              # Gradle module configuration
└── README.md
```

---

## Getting Started

### Prerequisites

| Requirement | Minimum Version | Notes |
|---|---|---|
| **Android Studio** | Koala / Ladybug+ | Kotlin DSL & Gradle 8+ support |
| **Android SDK** | API 24+ (Android 7.0) | Target API 34+ recommended |
| **Hardware** | Rear Camera with Auto-Focus | Required for live colorimetric capture |

### Installation & Build

1. **Clone the repository:**
   ```bash
   git clone [https://github.com/apqarinom1111/Quantitative_Digital_Food_Sensor.git](https://github.com/apqarinom1111/Quantitative_Digital_Food_Sensor.git)
   cd Quantitative_Digital_Food_Sensor
   ```

2. **Open in Android Studio:**
   Launch Android Studio, choose **File &rarr; Open**, select the cloned directory, and allow Gradle to sync all dependencies (`CameraX`, `TensorFlow Lite`).

3. **Run on a Physical Device:**
   Enable **USB Debugging** on your Android smartphone, connect it via USB, and press **Run (`Shift + F10`)**.

> [!TIP]
> **Best Measurement Accuracy:** Capture the indicator strip under diffuse lighting with the neutral white reference card visible inside the alignment guide to ensure optimal Bradford D65 white-point estimation.

---

## Roadmap

- [x] Integrate calibrated pH TensorFlow Lite regression model
- [x] Implement Bradford D65 chromatic adaptation transform
- [ ] Add multi-strip batch scanning mode
- [ ] Export time-series spoilage logs to CSV / JSON
- [ ] Publish signed APK under GitHub Releases

---

## Contributing

Contributions, calibration datasets, and colorimetric benchmarks are welcome:

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/multi-strip-scan`)
3. Commit your changes (`git commit -m "Add multi-strip ROI detection"`)
4. Push to the branch (`git push origin feature/multi-strip-scan`)
5. Open a Pull Request
