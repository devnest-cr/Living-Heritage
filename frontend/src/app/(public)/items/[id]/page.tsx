import ItemDetail from './ItemDetail';

export const instant = false;

export default async function ItemDetailPage({ params }: PageProps<'/items/[id]'>) {
  const { id } = await params;
  return <ItemDetail id={Number(id)} />;
}
