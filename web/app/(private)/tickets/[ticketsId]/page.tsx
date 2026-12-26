import { GoBack, TicketPageContent } from "@/components/tickets";

export default async function TicketDetailPage({
  params,
}: {
  params: Promise<{ ticketsId: string }>;
}) {
  const { ticketsId } = await params;

  return (
    <div className="px-4 md:px-6 lg:px-12 py-6">
      <GoBack />
      <TicketPageContent ticketCode={ticketsId} />
    </div>
  );
}
