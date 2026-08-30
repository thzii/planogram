import React, { useState, useRef } from 'react';
import { Upload, ArrowLeft, ChevronDown } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { planograms } from '../data/planograms';

const Analyze: React.FC = () => {
  const navigate = useNavigate();
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [selectedPlanogram, setSelectedPlanogram] = useState(planograms[0].id);
  const [uploadedImage, setUploadedImage] = useState<string | null>(null);
  const [isDragging, setIsDragging] = useState(false);

  const handleFileSelect = (file: File) => {
    // Validate file type
    const validTypes = ['image/jpeg', 'image/png', 'image/webp'];
    if (!validTypes.includes(file.type)) {
      alert('Please upload a JPG, PNG, or WebP image.');
      return;
    }

    // Validate file size (10MB)
    const maxSize = 10 * 1024 * 1024;
    if (file.size > maxSize) {
      alert('File size must be less than 10MB.');
      return;
    }

    // Read and preview the file
    const reader = new FileReader();
    reader.onload = (e) => {
      setUploadedImage(e.target?.result as string);
    };
    reader.readAsDataURL(file);
  };

  const handleFileInputChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      handleFileSelect(file);
    }
  };

  const handleDragOver = (e: React.DragEvent) => {
    e.preventDefault();
    setIsDragging(true);
  };

  const handleDragLeave = (e: React.DragEvent) => {
    e.preventDefault();
    setIsDragging(false);
  };

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    setIsDragging(false);
    const file = e.dataTransfer.files?.[0];
    if (file) {
      handleFileSelect(file);
    }
  };

  const handleAnalyze = () => {
    // Store analysis data for processing page
    localStorage.setItem('analysisData', JSON.stringify({
      planogramId: selectedPlanogram,
      imageUrl: uploadedImage,
    }));
    navigate('/processing');
  };

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Back button */}
          <div className="mb-6">
            <button
              onClick={() => navigate('/overview')}
              className="flex items-center gap-2 text-lt-muted hover:text-lt-text text-sm transition-colors font-medium"
            >
              <ArrowLeft className="w-4 h-4" />
              Back to Overview
            </button>
          </div>

          <div className="mb-10">
            <SectionLabel className="mb-4">Analysis Mode</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
              Analyze a shelf.
            </h1>
            <p className="mt-4 text-lt-muted text-base max-w-[500px] leading-relaxed">
              Upload a shelf image and select a Planogram to run Computer Vision analysis.
            </p>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            {/* Left: Upload Area */}
            <div className="lt-card overflow-hidden">
              <div className="px-5 py-4 border-b border-lt-border">
                <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium">
                  Upload Shelf Image
                </span>
              </div>

              <div className="p-6">
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  onChange={handleFileInputChange}
                  className="hidden"
                />
                {uploadedImage ? (
                  <div className="relative aspect-video rounded-xl overflow-hidden bg-lt-elevated">
                    <img
                      src={uploadedImage}
                      alt="Uploaded shelf"
                      className="w-full h-full object-cover"
                    />
                    <button
                      onClick={() => setUploadedImage(null)}
                      className="absolute top-3 right-3 bg-white/80 hover:bg-white text-lt-text text-xs px-3 py-1.5 rounded-full transition-colors shadow-sm font-medium"
                    >
                      Remove
                    </button>
                  </div>
                ) : (
                  <div
                    onDragOver={handleDragOver}
                    onDragLeave={handleDragLeave}
                    onDrop={handleDrop}
                    onClick={() => fileInputRef.current?.click()}
                    className={`border-2 border-dashed rounded-xl p-12 flex flex-col items-center gap-4 transition-colors cursor-pointer ${
                      isDragging
                        ? 'border-[#e8702a] bg-[#e8702a]/5'
                        : 'border-lt-border-strong hover:border-[#e8702a]/40 hover:bg-lt-elevated/50'
                    }`}
                  >
                    <Upload className="w-8 h-8 text-lt-dim" />
                    <div className="text-center">
                      <p className="text-lt-muted text-sm mb-1">
                        Drop a shelf image here
                      </p>
                      <p className="text-lt-dim text-xs">
                        JPG, PNG, WebP up to 10MB
                      </p>
                    </div>
                  </div>
                )}
              </div>
            </div>

            {/* Right: Analysis Setup */}
            <div className="space-y-4">
              {/* Planogram Selection */}
              <div className="lt-card p-5">
                <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-4">
                  Planogram
                </span>
                
                <div className="relative">
                  <select
                    value={selectedPlanogram}
                    onChange={(e) => setSelectedPlanogram(e.target.value)}
                    className="w-full bg-lt-elevated border border-lt-border rounded-xl px-4 py-3 text-lt-text text-sm appearance-none cursor-pointer focus:outline-none focus:border-[#e8702a]/40 transition-colors"
                  >
                    {planograms.map((pg) => (
                      <option key={pg.id} value={pg.id}>
                        {pg.name} — {pg.aisle}
                      </option>
                    ))}
                  </select>
                  <ChevronDown className="absolute right-4 top-1/2 -translate-y-1/2 w-4 h-4 text-lt-dim pointer-events-none" />
                </div>

                {selectedPlanogram && (
                  <div className="mt-4 p-4 bg-lt-elevated rounded-xl border border-lt-border">
                    <div className="flex items-center justify-between text-sm">
                      <span className="text-lt-muted">Category</span>
                      <span className="text-lt-text font-medium">
                        {planograms.find((p) => p.id === selectedPlanogram)?.category}
                      </span>
                    </div>
                    <div className="flex items-center justify-between text-sm mt-2">
                      <span className="text-lt-muted">Layout</span>
                      <span className="text-lt-text font-medium">
                        {planograms.find((p) => p.id === selectedPlanogram)?.rows} × {planograms.find((p) => p.id === selectedPlanogram)?.columns}
                      </span>
                    </div>
                  </div>
                )}
              </div>

              {/* Analysis Options */}
              <div className="lt-card p-5">
                <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-4">
                  Analysis
                </span>
                
                <div className="space-y-3">
                  <div className="flex items-center gap-3">
                    <div className="w-5 h-5 rounded bg-[#3D8B41]/15 border border-[#3D8B41]/50 flex items-center justify-center">
                      <div className="w-2.5 h-2.5 rounded-sm bg-[#3D8B41]" />
                    </div>
                    <span className="text-lt-text text-sm">Product Detection</span>
                  </div>
                  <div className="flex items-center gap-3">
                    <div className="w-5 h-5 rounded bg-[#3D8B41]/15 border border-[#3D8B41]/50 flex items-center justify-center">
                      <div className="w-2.5 h-2.5 rounded-sm bg-[#3D8B41]" />
                    </div>
                    <span className="text-lt-text text-sm">Planogram Comparison</span>
                  </div>
                  <div className="flex items-center gap-3 opacity-50">
                    <div className="w-5 h-5 rounded border border-lt-border-strong" />
                    <span className="text-lt-muted text-sm">OOD Detection (Experimental)</span>
                  </div>
                </div>
              </div>

              {/* Analyze Button */}
              <button
                onClick={handleAnalyze}
                disabled={!uploadedImage}
                className="w-full bg-[#e8702a] hover:bg-[#d2611f] disabled:bg-lt-elevated disabled:text-lt-dim disabled:cursor-not-allowed text-white text-sm font-medium px-6 py-3 rounded-full transition-all hover:scale-[1.02] active:scale-95 hover:shadow-lg hover:shadow-[#e8702a]/25 focus:outline-none"
              >
                Analyze Shelf
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Analyze;
