import LegalDocumentView from '@/components/legal/LegalDocumentView';
import { PRIVACY_POLICY } from '@/constants/legal/privacyPolicy.constant';

export default function PrivacyPolicy() {
  return <LegalDocumentView doc={PRIVACY_POLICY} />;
}
