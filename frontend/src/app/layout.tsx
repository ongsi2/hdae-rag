import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "RAG 문서 Q&A 서비스",
  description: "PDF 문서 기반 RAG 질의응답 서비스",
};

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="ko">
      <body>
        <nav className="bg-white border-b border-gray-200 sticky top-0 z-50">
          <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
            <div className="flex justify-between h-16 items-center">
              <a href="/" className="flex items-center gap-2">
                <div className="w-8 h-8 bg-primary-600 rounded-lg flex items-center justify-center">
                  <span className="text-white font-bold text-sm">R</span>
                </div>
                <span className="font-semibold text-lg text-gray-900">
                  RAG Q&A
                </span>
              </a>
              <div className="flex gap-6">
                <a
                  href="/"
                  className="text-gray-600 hover:text-gray-900 text-sm font-medium transition"
                >
                  홈
                </a>
                <a
                  href="/chat"
                  className="text-gray-600 hover:text-gray-900 text-sm font-medium transition"
                >
                  채팅
                </a>
                <a
                  href="/dashboard"
                  className="text-gray-600 hover:text-gray-900 text-sm font-medium transition"
                >
                  대시보드
                </a>
              </div>
            </div>
          </div>
        </nav>
        <main>{children}</main>
      </body>
    </html>
  );
}
