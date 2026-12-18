import ExhibitionDetail from './ExhibitionDetail';

export const instant = false;

export default async function ExhibitionDetailPage({ params }: PageProps<'/exhibitions/[id]'>) {
  const { id } = await params;
  return <ExhibitionDetail id={Number(id)} />;
}
