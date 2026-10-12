export interface Detection {
  id: string;
  label: string;
  confidence: number;
  x: number;
  y: number;
  width: number;
  height: number;
}

export const BG_IMAGE_1 = '/images/base-terrain.jpg';

export const BG_IMAGE_2 = '/images/reveal-terrain.jpg';

export const BG_VIDEO = '/videos/hero-background.mp4';

export const BG_VIDEO_REMOTE =
  'https://d8j0ntlcm91z4.cloudfront.net/user_38xzZboKViGWJOttwIXH07lWA1P/hf_20260619_191346_9d19d66e-86a4-47f7-8dc6-712c1788c3b2.mp4';

export const detections: Detection[] = [
  { id: '1', label: 'Coca Cola 330ml', confidence: 0.974, x: 5, y: 10, width: 10, height: 15 },
  { id: '2', label: 'Coca Cola 330ml', confidence: 0.968, x: 16, y: 10, width: 10, height: 15 },
  { id: '3', label: 'Pepsi 330ml', confidence: 0.948, x: 28, y: 10, width: 10, height: 15 },
  { id: '4', label: 'Pepsi 330ml', confidence: 0.952, x: 40, y: 10, width: 10, height: 15 },
  { id: '5', label: 'Unknown', confidence: 0.0, x: 52, y: 10, width: 10, height: 15 },
];
