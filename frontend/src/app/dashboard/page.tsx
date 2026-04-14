"use client";

import { useState, useEffect } from "react";
import { getDocuments, getStats, deleteDocument } from "@/lib/api";
import {
  FileText,
  MessageSquare,
  Zap,
  Clock,
  Trash2,
  RefreshCw,
  Database,
  Loader2,
} from "lucide-react";

interface Document {
  id: number;
  filename: string;
  fileSize: number;
  totalChunks: number;
  status: string;
  createdAt: string;
}

interface Stats {
  totalDocuments: number;
  completedDocuments: number;
  processingDocuments: number;
  totalChunks: number;
  totalQuestions: number;
  totalTokensUsed: number;
  averageResponseTimeMs: number;
}

export default function DashboardPage() {
  const [documents, setDocuments] = useState<Document[]>([]);
  const [stats, setStats] = useState<Stats | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    loadData();
  }, []);

  async function loadData() {
    setLoading(true);
    try {
      const [docs, statsData] = await Promise.all([
        getDocuments(),
        getStats(),
      ]);
      setDocuments(docs);
      setStats(statsData);
    } catch (err) {
      console.error("Failed to load data", err);
    }
    setLoading(false);
  }

  async function handleDelete(id: number) {
    if (!confirm("이 문서를 삭제하시겠습니까?")) return;
    try {
      await deleteDocument(id);
      loadData();
    } catch {}
  }

  function formatBytes(bytes: number) {
    if (bytes < 1024) return bytes + " B";
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + " KB";
    return (bytes / (1024 * 1024)).toFixed(1) + " MB";
  }

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-[calc(100vh-4rem)]">
        <Loader2 className="w-8 h-8 text-primary-500 animate-spin" />
      </div>
    );
  }

  return (
    <div className="max-w-6xl mx-auto px-4 py-8">
      <div className="flex items-center justify-between mb-8">
        <h1 className="text-2xl font-bold text-gray-900">대시보드</h1>
        <button
          onClick={loadData}
          className="flex items-center gap-2 px-4 py-2 text-sm text-gray-600 border border-gray-300 rounded-lg hover:bg-gray-50 transition"
        >
          <RefreshCw size={14} /> 새로고침
        </button>
      </div>

      {/* Stats Cards */}
      {stats && (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-8">
          <StatCard
            icon={<FileText className="w-5 h-5 text-blue-600" />}
            label="전체 문서"
            value={stats.totalDocuments}
            sub={`${stats.completedDocuments} 완료 / ${stats.processingDocuments} 처리중`}
            bg="bg-blue-50"
          />
          <StatCard
            icon={<Database className="w-5 h-5 text-purple-600" />}
            label="전체 청크"
            value={stats.totalChunks}
            sub="벡터화된 텍스트 단위"
            bg="bg-purple-50"
          />
          <StatCard
            icon={<MessageSquare className="w-5 h-5 text-green-600" />}
            label="총 질문 수"
            value={stats.totalQuestions}
            sub={`토큰 사용: ${stats.totalTokensUsed.toLocaleString()}`}
            bg="bg-green-50"
          />
          <StatCard
            icon={<Clock className="w-5 h-5 text-orange-600" />}
            label="평균 응답 시간"
            value={`${(stats.averageResponseTimeMs / 1000).toFixed(1)}s`}
            sub="밀리초 기준"
            bg="bg-orange-50"
          />
        </div>
      )}

      {/* Documents Table */}
      <div className="bg-white border border-gray-200 rounded-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-gray-200">
          <h2 className="font-semibold text-gray-900">업로드된 문서</h2>
        </div>
        {documents.length === 0 ? (
          <div className="px-6 py-12 text-center text-gray-500">
            업로드된 문서가 없습니다.
          </div>
        ) : (
          <table className="w-full">
            <thead>
              <tr className="text-left text-xs font-medium text-gray-500 uppercase tracking-wider">
                <th className="px-6 py-3">파일명</th>
                <th className="px-6 py-3">크기</th>
                <th className="px-6 py-3">청크</th>
                <th className="px-6 py-3">상태</th>
                <th className="px-6 py-3">업로드일</th>
                <th className="px-6 py-3"></th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {documents.map((doc) => (
                <tr key={doc.id} className="hover:bg-gray-50 transition">
                  <td className="px-6 py-4">
                    <div className="flex items-center gap-2">
                      <FileText className="w-4 h-4 text-gray-400" />
                      <span className="text-sm font-medium text-gray-900 truncate max-w-xs">
                        {doc.filename}
                      </span>
                    </div>
                  </td>
                  <td className="px-6 py-4 text-sm text-gray-600">
                    {formatBytes(doc.fileSize)}
                  </td>
                  <td className="px-6 py-4 text-sm text-gray-600">
                    {doc.totalChunks}
                  </td>
                  <td className="px-6 py-4">
                    <StatusBadge status={doc.status} />
                  </td>
                  <td className="px-6 py-4 text-sm text-gray-500">
                    {new Date(doc.createdAt).toLocaleDateString("ko-KR")}
                  </td>
                  <td className="px-6 py-4">
                    <button
                      onClick={() => handleDelete(doc.id)}
                      className="text-gray-400 hover:text-red-500 transition"
                    >
                      <Trash2 size={16} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}

function StatCard({
  icon,
  label,
  value,
  sub,
  bg,
}: {
  icon: React.ReactNode;
  label: string;
  value: string | number;
  sub: string;
  bg: string;
}) {
  return (
    <div className="bg-white border border-gray-200 rounded-xl p-5">
      <div className="flex items-center gap-3 mb-3">
        <div className={`${bg} w-10 h-10 rounded-lg flex items-center justify-center`}>
          {icon}
        </div>
        <span className="text-sm text-gray-600">{label}</span>
      </div>
      <p className="text-2xl font-bold text-gray-900">{value}</p>
      <p className="text-xs text-gray-500 mt-1">{sub}</p>
    </div>
  );
}

function StatusBadge({ status }: { status: string }) {
  const styles: Record<string, string> = {
    COMPLETED: "bg-green-100 text-green-700",
    PROCESSING: "bg-yellow-100 text-yellow-700",
    FAILED: "bg-red-100 text-red-700",
  };

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${
        styles[status] || "bg-gray-100 text-gray-700"
      }`}
    >
      {status === "PROCESSING" && (
        <Loader2 className="w-3 h-3 mr-1 animate-spin" />
      )}
      {status}
    </span>
  );
}
