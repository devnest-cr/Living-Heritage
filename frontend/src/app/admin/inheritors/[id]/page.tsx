import InheritorEditor from './InheritorEditor';

export const instant = false;

export default async function AdminInheritorEditPage({
  params,
}: PageProps<'/admin/inheritors/[id]'>) {
  const { id } = await params;
  return <InheritorEditor id={id} />;
}
