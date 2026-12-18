import AdminLayout from '@/components/AdminLayout';

export const metadata = {
  title: '管理后台',
};

export default function AdminRootLayout({ children }: { children: React.ReactNode }) {
  return <AdminLayout>{children}</AdminLayout>;
}
