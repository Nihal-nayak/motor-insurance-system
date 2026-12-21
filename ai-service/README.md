# AI Vehicle Damage Assessment Service

A task-specific AI service for motor insurance claims management that localizes vehicle damage regions using **Torchvision Faster R-CNN (ResNet-50-FPN)** and generates structured findings for human claims adjusters.

> **CRITICAL BUSINESS & ADVISORY NOTICE**  
> This service provides advisory vehicle damage detection and provisional severity estimations to assist licensed claims adjusters.  
> It **never** automatically authorizes, declines, or settles insurance claims.

---

## 1. System Architecture

- **Object Detection Architecture:** Torchvision Faster R-CNN with ResNet-50-FPN backbone.
- **Transfer Learning:** Initialized from COCO-pretrained weights (`FasterRCNN_ResNet50_FPN_Weights.DEFAULT`), with the classification head replaced for CarDD classes.
- **License:** Torchvision is licensed under the permissive **BSD-3-Clause** license.
- **Output Classes (7 classes):**
  - `0: __background__`
  - `1: dent` (Panel deformation / indentation)
  - `2: scratch` (Surface abrasion / clear-coat damage)
  - `3: crack` (Structural fissure in body panel or bumper)
  - `4: glass shatter` (Shattered / fractured window or windshield glass)
  - `5: lamp broken` (Broken headlight, taillight, or indicator assembly)
  - `6: tire flat` (Deflated or damaged wheel tire)
- **Framework:** FastAPI, PyTorch, Torchvision, Pillow, OpenCV, NumPy, scikit-learn.

---

## 2. Inference Options

The service supports two complementary inference backends:

### Option A: Roboflow Cloud Computer Vision (Recommended for Immediate Live Detections)
- Queries a trained vehicle damage detection model hosted on [Roboflow Universe](https://universe.roboflow.com/search?q=car+damage+detection).
- Returns genuine bounding box coordinates, class labels, and confidence scores.
- Bounding boxes are converted from Roboflow center format `(cx, cy, w, h)` to corner format `[xmin, ymin, xmax, ymax]`.
- Class names are normalized to the 6 standard damage categories (`dent`, `scratch`, `crack`, `glass shatter`, `lamp broken`, `tire flat`).
- Configured purely via environment variables in `.env` (`ROBOFLOW_API_KEY` and `ROBOFLOW_MODEL_ID`).

### Option B: Local Faster R-CNN (ResNet-50-FPN)
- Self-hosted PyTorch model trained locally on the CarDD dataset.
- Requires downloading the official CarDD dataset from USTC and training via `python train.py`.
- Point `MODEL_PATH=models/cardd_faster_rcnn_best.pth` when weights are ready.
- Runs on local NVIDIA RTX 3050 GPU (CUDA) or CPU fallback.

If neither is configured, the service responds with honest `MODEL_NOT_CONFIGURED` status and zero confidence.

---

## 3. Dataset: CarDD (Car Damage Detection)

### Official Dataset Information
- **Official Website:** [https://cardd-ustc.github.io/](https://cardd-ustc.github.io/)
- **Paper:** *"CarDD: A New Dataset for Vision-Based Car Damage Detection"* (IEEE T-ITS 2023)
- **Annotations:** COCO bounding box and polygon instance format.

### License & Access Requirements
- CarDD is released by the University of Science and Technology of China (USTC) strictly for **non-commercial academic and research evaluation**.
- Users must download the dataset directly from the authors' official Google Drive / Baidu Pan links provided on their official website.
- **Do not download from unlicensed third-party mirrors.**
- **Important:** CarDD provides spatial damage category annotations. It does **not** provide insurance severity or financial loss ground truth. Severity is computed via a separate advisory heuristic component.

### Expected Dataset Directory Structure
```
data/cardd/
├── annotations/
│   ├── instances_train.json
│   ├── instances_val.json
│   └── instances_test.json (optional)
└── images/
    ├── 000001.jpg
    ├── 000002.jpg
    └── ...
```

---

## 3. Environment Setup & Installation

### Hardware Requirements
- **NVIDIA GPU:** Supported (CUDA 12.x+). On a 4 GB VRAM GPU (such as RTX 3050 Laptop), use `--batch-size 2`.
- **CPU:** Fully supported as fallback for inference and lightweight training.

### Step 1: Create Virtual Environment

```powershell
cd D:\Guidewire\Motor_Insurance\ai-service

# Using Anaconda Python (recommended)
& "C:\ProgramData\anaconda3\python.exe" -m venv venv

# Activate the virtual environment
.\venv\Scripts\Activate.ps1
```

### Step 2: Install PyTorch & Dependencies

**Option A: For NVIDIA GPU (CUDA 12.4)**
```powershell
pip install torch torchvision --index-url https://download.pytorch.org/whl/cu124
pip install -r requirements.txt
```

**Option B: For CPU Only**
```powershell
pip install torch torchvision --index-url https://download.pytorch.org/whl/cpu
pip install -r requirements.txt
```

### Step 3: Configure Environment Variables

```powershell
Copy-Item .env.example .env
```

---

## 4. Training Pipeline

### Training on the CarDD Dataset
```powershell
python train.py --data-dir "data/cardd" --output-dir "models" --epochs 15 --batch-size 2 --lr 0.005
```

### Key Training Options:
- `--data-dir`: Root path of the CarDD dataset.
- `--output-dir`: Output folder where `.pth` checkpoints are saved (default: `models/`).
- `--epochs`: Number of training epochs (default: `15`).
- `--batch-size`: Batch size (default: `2`, recommended for 4 GB VRAM).
- `--device`: `auto` (detects CUDA, falls back to CPU), `cuda`, or `cpu`.
- `--no-pretrained`: Train from scratch instead of using COCO transfer learning.

### Quick Dry-Run Verification (Synthetic Sample):
If you do not yet have the full CarDD dataset downloaded, test the entire training code path using a synthetic miniature dataset:
```powershell
python train.py --sample-run
```

---

## 5. Model Evaluation Pipeline

Evaluate a trained checkpoint against validation/test annotations to compute **actual, un-fabricated metrics**:

```powershell
python evaluate.py --checkpoint models/cardd_faster_rcnn_best.pth --data-dir data/cardd --split val
```

### Evaluated Metrics:
- **Precision:** $\frac{\text{True Positives}}{\text{True Positives} + \text{False Positives}}$
- **Recall:** $\frac{\text{True Positives}}{\text{Total Ground Truth}}$
- **mAP@50:** Mean Average Precision at IoU threshold = 0.50
- **mAP@75:** Mean Average Precision at IoU threshold = 0.75
- **mAP@50:95:** Standard COCO 10-threshold metric ($0.50 \le \text{IoU} \le 0.95$ with step 0.05)
- **Per-Class Breakdown:** Evaluated independently for all 6 categories (`dent`, `scratch`, `crack`, `glass shatter`, `lamp broken`, `tire flat`).

### Verify Evaluation Pipeline:
```powershell
python evaluate.py --sample-eval
```

---

## 6. Prediction Visualization

Render damage bounding boxes, category tags, confidence scores, and advisory severity onto vehicle photos:

```powershell
python visualize.py --image "sample_damage.jpg" --checkpoint models/cardd_faster_rcnn_best.pth --output "annotated.jpg"
```

### Generate Visualizer Demo:
```powershell
python visualize.py --demo
```
Generates `annotated_damage.jpg` showing sample detections, color-coded categories, and the severity header banner.

---

## 7. Provisional Severity Estimation

The `ProvisionalSeverityEstimator` component estimates damage severity based on explicit triage rules:

| Severity Level | Criteria | Example Damage |
| :--- | :--- | :--- |
| **`MINOR`** | Cosmetic surface-level defects; total damage area $< 3\%$ of image | Minor scratches, paint scuffs |
| **`MODERATE`** | Panel deformation or component fracture; repairable parts | Bumper dents, cracked lamp, door dent |
| **`SEVERE`** | Structural safety hazard or extensive surface impact ($> 15\%$ area) | Shattered windshield, 4+ accumulated damage regions |
| **`CRITICAL`** | Multi-system severe failure | Shattered glass combined with deformed structural panels |
| **`UNKNOWN`** | No damage detected or detections below confidence threshold | Undamaged vehicle or low-confidence photo |

---

## 8. Starting the FastAPI Microservice

```powershell
# Start FastAPI with Uvicorn
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```

Interactive Swagger API docs available at: **http://localhost:8000/docs**

### Endpoints:

#### 1. `GET /health`
Returns service status, model readiness, and compute device.

**Example Response:**
```json
{
  "status": "UP",
  "modelReady": true,
  "modelName": "cardd-faster-rcnn-resnet50-fpn",
  "modelVersion": "1.0.0",
  "provider": "motor-insurance-ai",
  "device": "cuda:0"
}
```

*(If weights are missing, `"modelReady": false` is returned).*

#### 2. `POST /api/v1/assess-damage`
Accepts multipart form-data vehicle damage images (JPEG or PNG, max 10 MB).

**Example Response (when model is loaded):**
```json
{
  "provider": "motor-insurance-ai",
  "modelName": "cardd-faster-rcnn-resnet50-fpn",
  "modelVersion": "1.0.0",
  "severity": "MODERATE",
  "confidence": 0.8824,
  "findings": "Detected 2 damage region(s): dent (88.2%), scratch (76.5%). Provisional Severity: MODERATE. Primary damage type is 'MODERATE' across 2 detected region(s). [Advisory heuristic only — subject to certified adjuster physical review].",
  "detectedDamages": [
    {
      "category": "dent",
      "confidence": 0.8824,
      "box": {
        "xmin": 142.5,
        "ymin": 210.0,
        "xmax": 320.0,
        "ymax": 380.0
      },
      "area_ratio": 0.048,
      "description": "Depression or contour deformation on vehicle body panel"
    }
  ],
  "detectedComponents": [
    {
      "component": "dent",
      "confidence": 0.8824,
      "description": "Depression or contour deformation on vehicle body panel"
    }
  ],
  "assessmentStatus": "COMPLETED",
  "warnings": [
    "Advisory Notice: AI damage assessment is intended for triage decision support only. It does not automatically authorize, settle, or decline insurance claims."
  ]
}
```

**Example Response (when weights are not yet installed):**
```json
{
  "provider": "motor-insurance-ai",
  "modelName": "cardd-faster-rcnn-resnet50-fpn",
  "modelVersion": "1.0.0",
  "severity": "UNKNOWN",
  "confidence": 0.0,
  "findings": "Vehicle damage detection model is not yet configured. The image passed validation, but inference was not executed because no trained CarDD model checkpoint (.pth) is loaded.",
  "detectedDamages": [],
  "detectedComponents": [],
  "assessmentStatus": "MODEL_NOT_CONFIGURED",
  "warnings": [
    "MODEL_NOT_CONFIGURED: No trained weights file found at 'models/cardd_faster_rcnn_best.pth'. Assessment results cannot be generated."
  ]
}
```

---

## 9. Running Tests

```powershell
python -m pytest tests/ -v
```

Tests verify:
- CarDD dataset validation and synthetic data creation.
- COCO bounding box coordinate conversion to `[x1, y1, x2, y2]`.
- Provisional severity estimator rules across all levels (MINOR, MODERATE, SEVERE, CRITICAL, UNKNOWN).
- Precision, Recall, IoU, and Average Precision (AP) mathematical calculations.
- Visualizer bounding box and banner rendering.
- FastAPI endpoint request validation and error statuses.

---

## 10. Integration with Spring Boot

The Spring Boot backend interacts with this service through `DamageAssessmentService`:
1. Adjuster requests assessment: `POST /api/claims/{claimNumber}/evidence/{evidenceId}/assessments`.
2. Spring Boot retrieves the stored evidence photo and sends a multipart request to `POST http://localhost:8000/api/v1/assess-damage`.
3. Response is parsed via Jackson 3 and persisted into MySQL `damage_assessments` table (`findings_json`, `severity`, `confidence`, `assessment_status`, `provider`, `model_name`).
4. Human adjuster reviews the advisory assessment findings.
