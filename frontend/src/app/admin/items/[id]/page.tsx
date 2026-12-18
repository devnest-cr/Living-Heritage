import ItemEditor from './ItemEditor';

export const instant = false;

export default async function AdminItemEditPage({ params }: PageProps<'/admin/items/[id]'>) {
  const { id } = await params;
  return <ItemEditor id={id} />;
}
