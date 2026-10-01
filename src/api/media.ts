import axiosClient from './axiosClient';

export const uploadMedia = async (file: File, purpose: string): Promise<string> => {
  const formData = new FormData();
  formData.append('file', file);
  formData.append('purpose', purpose);
  
  const response = await axiosClient.post('/media/upload', formData, {
    headers: {
      'Content-Type': 'multipart/form-data',
    },
  });
  
  return response.data.fileUrl; // assuming UploadResponse has fileUrl based on mapper
};
