import axiosClient from './axiosClient';

export const uploadMedia = async (file: File, purpose: 'INSPECTION_IMAGE' | 'PRODUCT_REFERENCE'): Promise<string> => {
  // Preserve Analyze's WebP input support without adding a server image-codec dependency.
  let upload = file;
  if (file.type === 'image/webp') {
    const bitmap = await createImageBitmap(file);
    try {
      if (bitmap.width * bitmap.height > 20_000_000) throw new Error('Image dimensions exceed upload limit.');
      const canvas = document.createElement('canvas');
      canvas.width = bitmap.width;
      canvas.height = bitmap.height;
      const context = canvas.getContext('2d');
      if (!context) throw new Error('Unable to prepare image.');
      context.drawImage(bitmap, 0, 0);
      const png = await new Promise<Blob>((resolve, reject) => {
        canvas.toBlob(blob => blob ? resolve(blob) : reject(new Error('Unable to prepare image.')), 'image/png');
      });
      upload = new File([png], 'upload.png', { type: 'image/png' });
    } finally { bitmap.close(); }
  }
  const formData = new FormData();
  formData.append('file', upload);
  formData.append('purpose', purpose);
  
  const response = await axiosClient.post<{ fileUrl: string; message: string }>('/media/upload', formData, {
    headers: {
      'Content-Type': 'multipart/form-data',
    },
  });
  
  if (!response.data.fileUrl) throw new Error('Upload response is missing fileUrl');
  return response.data.fileUrl;
};
