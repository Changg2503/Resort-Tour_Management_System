import { useState } from 'react';
import { Form, Input, Rate, Button, message } from 'antd';
import { authService, getStoredUser } from '../../services/authService';
import danhGiaService from '../../services/danhGiaService';

interface ReviewFormProps {
  tourId: string;
  onSuccess?: () => void;
}

export default function ReviewForm({ tourId, onSuccess }: ReviewFormProps) {
  const [form] = Form.useForm();
  const [submitting, setSubmitting] = useState(false);
  const user = getStoredUser();

  const onFinish = async (values: { rating: number; comment?: string }) => {
    if (!user) {
      message.error('Vui lòng đăng nhập để gửi đánh giá.');
      return;
    }
    
    setSubmitting(true);
    try {
      await danhGiaService.submitReview({
        targetId: tourId,
        rating: values.rating,
        comment: values.comment,
      });
      message.success('Đánh giá của bạn đã được gửi thành công!');
      form.resetFields();
      if (onSuccess) onSuccess();
    } catch (error: any) {
      message.error(error.message || 'Không thể gửi đánh giá lúc này.');
    } finally {
      setSubmitting(false);
    }
  };

  if (!user) {
    return (
      <div className="bg-gray-50 p-6 rounded-xl border border-gray-100 text-center">
        <p className="text-gray-600 mb-0">Vui lòng đăng nhập để để lại đánh giá của bạn.</p>
      </div>
    );
  }

  return (
    <div className="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <h3 className="text-lg font-semibold text-gray-800 mb-4">Viết đánh giá của bạn</h3>
      <Form
        form={form}
        layout="vertical"
        onFinish={onFinish}
        initialValues={{ rating: 5 }}
      >
        <Form.Item
          name="rating"
          label="Điểm đánh giá"
          rules={[{ required: true, message: 'Vui lòng chọn số sao' }]}
        >
          <Rate className="text-yellow-400" />
        </Form.Item>

        <Form.Item
          name="comment"
          label="Bình luận (Tùy chọn)"
        >
          <Input.TextArea 
            rows={4} 
            placeholder="Chia sẻ trải nghiệm của bạn về tour này..."
            className="rounded-lg" 
          />
        </Form.Item>

        <Form.Item className="mb-0 text-right">
          <Button 
            type="primary" 
            htmlType="submit" 
            loading={submitting}
            className="px-6 rounded-lg font-medium"
          >
            Gửi đánh giá
          </Button>
        </Form.Item>
      </Form>
    </div>
  );
}
