import { useState, useEffect } from 'react';
import { Modal, Form, Input, InputNumber, Checkbox, Button, message, Alert } from 'antd';
import datTourService from '../../services/datTourService';
import { getStoredUser } from '../../services/authService';

interface BookTourModalProps {
  visible: boolean;
  onCancel: () => void;
  lichKhoiHanhId: string | null;
  departureDate?: string;
  maxCapacity?: number;
}

export default function BookTourModal({ visible, onCancel, lichKhoiHanhId, departureDate, maxCapacity }: BookTourModalProps) {
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [chargeToRoom, setChargeToRoom] = useState(false);
  const user = getStoredUser();

  useEffect(() => {
    if (visible && user) {
      form.setFieldsValue({
        contactName: user.fullName,
        contactPhone: user.phone || '',
        numParticipants: 1,
        chargeToRoom: false
      });
      setChargeToRoom(false);
    }
  }, [visible, user, form]);

  const onFinish = async (values: any) => {
    if (!lichKhoiHanhId) return;
    
    setLoading(true);
    try {
      await datTourService.bookTour({
        lichKhoiHanhId,
        contactName: values.contactName,
        contactPhone: values.contactPhone,
        numParticipants: values.numParticipants,
        chargeToRoom: values.chargeToRoom,
        datPhongId: values.datPhongId,
      });
      message.success('Đặt tour thành công! Chúc bạn có một chuyến đi vui vẻ.');
      form.resetFields();
      onCancel();
    } catch (error: any) {
      message.error(error.message || 'Có lỗi xảy ra khi đặt tour.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal
      title={<span className="text-xl font-bold text-gray-800">Đặt Tour</span>}
      open={visible}
      onCancel={onCancel}
      footer={null}
      centered
      destroyOnClose
      maskClosable={false}
    >
      <div className="mb-6">
        <Alert 
          message="Thông tin khởi hành" 
          description={
            <div>
              Ngày đi: <strong>{departureDate}</strong> <br/>
              Số ghế trống tối đa: <strong>{maxCapacity || 'Đang cập nhật'}</strong>
            </div>
          } 
          type="info" 
          showIcon 
          className="rounded-lg bg-blue-50 border-blue-200"
        />
      </div>

      <Form
        form={form}
        layout="vertical"
        onFinish={onFinish}
        initialValues={{ chargeToRoom: false }}
      >
        <Form.Item
          name="contactName"
          label="Tên liên hệ"
          rules={[{ required: true, message: 'Vui lòng nhập tên liên hệ' }]}
        >
          <Input size="large" className="rounded-lg" placeholder="Nhập tên người đại diện" />
        </Form.Item>

        <Form.Item
          name="contactPhone"
          label="Số điện thoại"
          rules={[{ required: true, message: 'Vui lòng nhập số điện thoại' }]}
        >
          <Input size="large" className="rounded-lg" placeholder="Nhập số điện thoại liên hệ" />
        </Form.Item>

        <Form.Item
          name="numParticipants"
          label="Số người tham gia"
          rules={[{ required: true, message: 'Vui lòng nhập số lượng' }]}
        >
          <InputNumber 
            size="large" 
            className="w-full rounded-lg" 
            min={1} 
            max={maxCapacity || 99}
            placeholder="Nhập số lượng người"
          />
        </Form.Item>

        <Form.Item name="chargeToRoom" valuePropName="checked" className="mb-2">
          <Checkbox 
            onChange={(e) => setChargeToRoom(e.target.checked)}
            className="font-medium text-gray-700"
          >
            Thêm chi phí vào tiền phòng (Charge to Room)
          </Checkbox>
        </Form.Item>

        {chargeToRoom && (
          <Form.Item
            name="datPhongId"
            label="Mã đặt phòng (Booking ID)"
            rules={[{ required: true, message: 'Vui lòng nhập mã đặt phòng để tính phí' }]}
            className="mt-2 bg-gray-50 p-4 rounded-lg border border-gray-200"
          >
            <Input size="large" placeholder="Nhập mã đặt phòng hiện tại của bạn" className="rounded-md" />
          </Form.Item>
        )}

        <div className="flex justify-end gap-3 mt-8">
          <Button size="large" onClick={onCancel} className="rounded-lg font-medium">
            Hủy
          </Button>
          <Button size="large" type="primary" htmlType="submit" loading={loading} className="rounded-lg font-medium">
            Xác nhận đặt tour
          </Button>
        </div>
      </Form>
    </Modal>
  );
}
