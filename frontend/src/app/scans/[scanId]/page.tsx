import { ScanResultView } from "../../components/ScanResultView";

type ScanDetailPageProps = {
  params: Promise<{
    scanId: string;
  }>;
};

export default async function ScanDetailPage({ params }: ScanDetailPageProps) {
  const { scanId } = await params;

  return <ScanResultView scanId={scanId} />;
}
