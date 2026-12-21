"""
Standalone Verification Script for Roboflow Hosted Vehicle Damage Workflow.

Executes:
    client.run_workflow(
        workspace_name="nihalps-workspace",
        workflow_id="general-segmentation-api-2",
        images={"image": image_path},
        use_cache=True
    )

Usage:
    python test_workflow_live.py --image path/to/accident_photo.jpg

Or passing API key directly:
    python test_workflow_live.py --image path/to/accident_photo.jpg --api-key YOUR_API_KEY
"""

import argparse
import json
import os
import sys
from pathlib import Path
from PIL import Image

current_dir = Path(__file__).resolve().parent
if str(current_dir) not in sys.path:
    sys.path.insert(0, str(current_dir))

from app.config import settings
from app.services.damage_detector import assess_damage
from app.services.roboflow_provider import RoboflowError, RoboflowProvider


def main():
    parser = argparse.ArgumentParser(
        description="Verify Roboflow hosted workflow general-segmentation-api-2 on a real accident image."
    )
    parser.add_argument(
        "--image",
        type=str,
        required=True,
        help="Path to the real vehicle accident photograph (JPEG/PNG).",
    )
    parser.add_argument(
        "--api-key",
        type=str,
        default="",
        help="Roboflow API key (or set via ROBOFLOW_API_KEY environment variable).",
    )
    parser.add_argument(
        "--workspace",
        type=str,
        default="nihalps-workspace",
        help="Roboflow workspace name (default: nihalps-workspace).",
    )
    parser.add_argument(
        "--workflow-id",
        type=str,
        default="general-segmentation-api-2",
        help="Roboflow workflow ID (default: general-segmentation-api-2).",
    )

    args = parser.parse_args()

    # Resolve API Key
    api_key = args.api_key or os.environ.get("ROBOFLOW_API_KEY") or settings.roboflow_api_key
    if not api_key:
        print("\n[ERROR] No Roboflow API key provided.")
        print("Please set ROBOFLOW_API_KEY in ai-service/.env or pass --api-key <YOUR_KEY>\n")
        sys.exit(1)

    os.environ["ROBOFLOW_API_KEY"] = api_key
    os.environ["ROBOFLOW_WORKSPACE"] = args.workspace
    os.environ["ROBOFLOW_WORKFLOW_ID"] = args.workflow_id

    # Verify image exists
    img_path = Path(args.image)
    if not img_path.is_file():
        print(f"\n[ERROR] Image file not found: {img_path}\n")
        sys.exit(1)

    print("=" * 72)
    print("  ROBOFLOW WORKFLOW LIVE INFERENCE VERIFICATION")
    print("=" * 72)
    print(f"Image File:   {img_path.resolve()}")
    print(f"Workspace:    {args.workspace}")
    print(f"Workflow ID:  {args.workflow_id}")
    print(f"API Endpoint: {settings.roboflow_api_url}")
    print("=" * 72)

    with open(img_path, "rb") as f:
        image_bytes = f.read()

    try:
        pil_img = Image.open(img_path)
        img_w, img_h = pil_img.size
        print(f"Image Dimensions: {img_w}x{img_h} px | Size: {len(image_bytes)} bytes\n")
    except Exception as e:
        print(f"[ERROR] Failed to decode image: {e}")
        sys.exit(1)

    # Step 1: Direct provider invocation to inspect raw response
    provider = RoboflowProvider()
    print("[1/2] Invoking Roboflow Hosted Workflow...")

    try:
        damages, components, top_conf, metadata = provider.detect_damage(
            image_bytes=image_bytes,
            image_width=img_w,
            image_height=img_h,
        )

        print("\n--- WORKFLOW METADATA & ENVELOPE INSPECTION ---")
        print(json.dumps(metadata, indent=2, default=str))

        print(f"\n--- EXTRACTED DETECTIONS ({len(damages)} item(s)) ---")
        for idx, d in enumerate(damages, 1):
            box = d.box
            print(
                f"  [{idx}] Category: {d.category} | Confidence: {d.confidence * 100:.1f}% | "
                f"Box: [{box.xmin:.1f}, {box.ymin:.1f}, {box.xmax:.1f}, {box.ymax:.1f}] | "
                f"Area: {d.area_ratio * 100:.2f}% | Desc: {d.description}"
            )

    except RoboflowError as err:
        print(f"\n[ROBOFLOW API ERROR] {err}\n")
        sys.exit(1)
    except Exception as err:
        print(f"\n[UNEXPECTED ERROR] {err}\n")
        import traceback
        traceback.print_exc()
        sys.exit(1)

    # Step 2: Full assessment matching Spring Boot contract
    print("\n[2/2] Generating Normalized Damage Assessment Response...")
    assessment = assess_damage(image_bytes)

    print("\n======================================================================")
    print("  FINAL ASSESSMENT RESPONSE (Matching Spring Boot DTO & MySQL Entity)")
    print("======================================================================")
    print(json.dumps(assessment.model_dump(by_alias=True), indent=2))
    print("======================================================================\n")


if __name__ == "__main__":
    main()
