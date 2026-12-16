import { Platform } from 'react-native';
import * as Print from 'expo-print';
import * as Sharing from 'expo-sharing';
import type { Assessment } from './api';
import { buildReportHtml } from './logic/report';

/** Builds the progress report and opens the print dialog (web) or the share sheet (native). */
export async function exportReportPdf(history: Assessment[]): Promise<void> {
  const html = buildReportHtml(history);
  if (Platform.OS === 'web') {
    await Print.printAsync({ html });
    return;
  }
  const { uri } = await Print.printToFileAsync({ html });
  if (await Sharing.isAvailableAsync()) await Sharing.shareAsync(uri, { mimeType: 'application/pdf', dialogTitle: 'Informe de progreso' });
}
