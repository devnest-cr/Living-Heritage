import InheritorDetail from './InheritorDetail';

export const instant = false;

export default async function InheritorDetailPage({ params }: PageProps<'/inheritors/[id]'>) {
  const { id } = await params;
  return <InheritorDetail id={Number(id)} />;
}
