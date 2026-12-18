import type { Metadata } from "next";
import "./globals.css";
import ToastHost from "@/components/Toast";
import ConfirmHost from "@/components/Confirm";

export const metadata: Metadata = {
  title: {
    default: "非遗数字展馆",
    template: "%s · 非遗数字展馆",
  },
  description: "非物质文化遗产数字展馆：展品、传承人、专题展览、参观预约与数字化管理平台",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="zh-CN">
      <body>
        {children}
        <ToastHost />
        <ConfirmHost />
      </body>
    </html>
  );
}
