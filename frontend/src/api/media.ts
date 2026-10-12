import axiosClient from './axiosClient';

export const uploadMedia = async (file: File, purpose: 'INSPECTION_IMAGE' | 'PRODUCT_REFERENCE'): Promise<string> => {
  const formData = new FormData();
  formData.append('file', file);
  formData.append('purpose', purpose);

  const response = await axiosClient.post<{ fileUrl: string; message: string }>('/media/upload', formData, {
    headers: {
      'Content-Type': 'multipart/form-data',
    },
  });

  if (!response.data.fileUrl) throw new Error('Upload response is missing fileUrl');
  return response.data.fileUrl;
};
