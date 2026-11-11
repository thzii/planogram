import cv2
import numpy as np

from backend_client import download_media


def download_image(url: str, org_id: str) -> np.ndarray:
    """Downloads an image from URL and decodes it to an OpenCV BGR array, then converts to RGB."""
    image = np.asarray(bytearray(download_media(url, org_id)), dtype="uint8")
    image = cv2.imdecode(image, cv2.IMREAD_COLOR)
    if image is None:
        raise ValueError("Image could not be decoded")
    return cv2.cvtColor(image, cv2.COLOR_BGR2RGB)
