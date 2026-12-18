import ExhibitionEditor from './ExhibitionEditor';

export const instant = false;

export default async function AdminExhibitionEditPage({
  params,
}: PageProps<'/admin/exhibitions/[id]'>) {
  const { id } = await params;
  return <ExhibitionEditor id={id} />;
}
