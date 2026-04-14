"use client";

import { useState, useCallback } from "react";
import { useDropzone } from "react-dropzone";
import { uploadDocument } from "@/lib/api";
import { Upload, FileText, CheckCircle, AlertCircle, Loader2, ArrowRight } from "lucide-react";

interface UploadResult {
  documentId: number;
  filename: string;
  totalChunks: number;
  status: string;
}

export default function HomePage() {
  const [uploading, setUploading] = useState(false);
  const [results, setResults] = useState<UploadResult[]>([]);
  const [error, setError] = useState<string | null>(null);

  const onDrop = useCallback(async (acceptedFiles: File[]) => {
    setError(null);
    setUploading(true);

    for (const file of acceptedFiles) {
      try {
        const result = await uploadDocument(file);
        setResults((prev) => [result, ...prev]);
      } catch (err) {
        setError(`${file.name} 업로드 실패`);
      }
    }

    setUploading(false);
  }, []);

  const { getRootProps, getInputProps, isDragActive } = useDropzone({
    onDrop,
    accept: { "application/pdf": [".pdf"] },
    multiple: true,
  });

  return (
    <div className="min-h-[calc(100vh-4rem)]">
      {/* Hero */}
      <section className="bg-gradient-to-br from-primary-600 via-primary-700 to-primary-900 text-white">
        <div className="max-w-5xl mx-auto px-4 py-20 text-center">
          <h1 className="text-4xl sm:text-5xl font-bold mb-4 tracking-tight">
            RAG 문서 질의응답 서비스
          </h1>
          <p className="text-lg text-primary-100 mb-8 max-w-2xl mx-auto">
            PDF 문서를 업로드하면 AI가 내용을 분석하여, 자연어 질문에 정확한
            답변을 제공합니다. 벡터 검색 기반 RAG 파이프라인으로 구동됩니다.
          </p>
          <div className="flex gap-4 justify-center">
            <a
              href="/chat"
              className="bg-white text-primary-700 px-6 py-3 rounded-lg font-semibold hover:bg-primary-50 transition flex items-center gap-2"
            >
              채팅 시작하기 <ArrowRight size={18} />
            </a>
            <a
              href="/dashboard"
              className="border border-primary-300 text-white px-6 py-3 rounded-lg font-semibold hover:bg-primary-800 transition"
            >
              대시보드
            </a>
          </div>
        </div>
      </section>

      {/* Upload Section */}
      <section className="max-w-3xl mx-auto px-4 py-12">
        <h2 className="text-2xl font-bold text-gray-900 mb-6 text-center">
          문서 업로드
        </h2>

        <div
          {...getRootProps()}
          className={`border-2 border-dashed rounded-xl p-12 text-center cursor-pointer transition-all
            ${isDragActive
              ? "border-primary-500 bg-primary-50"
              : "border-gray-300 hover:border-primary-400 hover:bg-gray-50"
            }`}
        >
          <input {...getInputProps()} />
          {uploading ? (
            <div className="flex flex-col items-center gap-3">
              <Loader2 className="w-12 h-12 text-primary-500 animate-spin" />
              <p className="text-gray-600">업로드 및 처리 중...</p>
            </div>
          ) : (
            <div className="flex flex-col items-center gap-3">
              <Upload className="w-12 h-12 text-gray-400" />
              <p className="text-gray-600">
                PDF 파일을 드래그하거나 클릭하여 업로드하세요
              </p>
              <p className="text-sm text-gray-400">최대 50MB</p>
            </div>
          )}
        </div>

        {error && (
          <div className="mt-4 p-4 bg-red-50 border border-red-200 rounded-lg flex items-center gap-2 text-red-700">
            <AlertCircle size={18} />
            {error}
          </div>
        )}

        {results.length > 0 && (
          <div className="mt-6 space-y-3">
            <h3 className="font-semibold text-gray-700">업로드 결과</h3>
            {results.map((r, i) => (
              <div
                key={i}
                className="flex items-center gap-3 p-4 bg-white border border-gray-200 rounded-lg shadow-sm"
              >
                <FileText className="w-8 h-8 text-primary-500" />
                <div className="flex-1 min-w-0">
                  <p className="font-medium text-gray-900 truncate">
                    {r.filename}
                  </p>
                  <p className="text-sm text-gray-500">
                    {r.totalChunks}개 청크로 분할됨
                  </p>
                </div>
                <CheckCircle className="w-5 h-5 text-green-500" />
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Architecture */}
      <section className="bg-white border-t border-gray-200">
        <div className="max-w-5xl mx-auto px-4 py-16">
          <h2 className="text-2xl font-bold text-center mb-10">기술 아키텍처</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
            {[
              { title: "Spring Boot 3", desc: "Java 17 기반 백엔드 API, 비동기 처리, SSE 스트리밍" },
              { title: "pgvector", desc: "PostgreSQL 벡터 확장으로 유사도 검색 (cosine similarity)" },
              { title: "Redis", desc: "임베딩 캐싱 및 응답 캐싱으로 성능 최적화" },
              { title: "OpenAI", desc: "text-embedding-3-small + GPT-4o-mini RAG 파이프라인" },
            ].map((item) => (
              <div
                key={item.title}
                className="p-6 border border-gray-200 rounded-xl hover:shadow-md transition"
              >
                <h3 className="font-semibold text-gray-900 mb-2">{item.title}</h3>
                <p className="text-sm text-gray-600">{item.desc}</p>
              </div>
            ))}
          </div>
        </div>
      </section>
    </div>
  );
}
