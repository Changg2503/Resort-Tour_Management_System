import { useState, useEffect } from 'react';
import { Table, DatePicker, message, Checkbox, Tag } from 'antd';
import dayjs from 'dayjs';
import type { Dayjs } from 'dayjs';
import { datTourService } from '../../services/datTourService';
import type { ManifestProjection } from '../../types';

export default function GuideManifest() {
  const [date, setDate] = useState<Dayjs>(dayjs());
  const [manifest, setManifest] = useState<ManifestProjection[]>([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    fetchManifest(date.format('YYYY-MM-DD'));
  }, [date]);

  const fetchManifest = async (dateStr: string) => {
    setLoading(true);
    try {
      const data = await datTourService.getManifest(dateStr);
      setManifest(data);
    } catch (error: any) {
      message.error(error.message || 'Lỗi khi tải danh sách hành khách.');
      setManifest([]);
    } finally {
      setLoading(false);
    }
  };

  const columns = [
    {
      title: 'Điểm danh',
      key: 'attendance',
      render: () => <Checkbox className="scale-125 ml-4" />,
      width: 100,
    },
    {
      title: 'Mã Booking',
      dataIndex: 'bookingCode',
      key: 'bookingCode',
      render: (text: string) => <span className="font-semibold text-navy-900">{text}</span>,
    },
    {
      title: 'Khách hàng',
      dataIndex: 'contactName',
      key: 'contactName',
    },
    {
      title: 'Số điện thoại',
      dataIndex: 'contactPhone',
      key: 'contactPhone',
    },
    {
      title: 'Số lượng (Khách)',
      dataIndex: 'numParticipants',
      key: 'numParticipants',
      render: (num: number) => <span className="font-bold text-gold-600">{num}</span>,
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      render: (status: string) => {
        let color = 'default';
        if (status === 'CONFIRMED') color = 'green';
        if (status === 'PENDING') color = 'orange';
        if (status === 'CANCELLED') color = 'red';
        return <Tag color={color} className="font-medium">{status}</Tag>;
      },
    },
  ];

  return (
    <div className="bg-white p-6 rounded-2xl shadow-soft">
      <div className="flex items-center justify-between mb-8">
        <div>
          <h2 className="text-2xl font-black text-navy-900">Danh Sách Hành Khách (Manifest)</h2>
          <p className="text-ink-400 mt-1">Dành cho Hướng dẫn viên kiểm tra danh sách tour trong ngày.</p>
        </div>
        <div>
          <label className="mr-3 font-semibold text-ink-600">Chọn ngày khởi hành:</label>
          <DatePicker 
            value={date} 
            onChange={(d) => d && setDate(d)} 
            format="DD/MM/YYYY" 
            allowClear={false}
            className="rounded-lg"
          />
        </div>
      </div>

      <Table 
        columns={columns} 
        dataSource={manifest} 
        rowKey="bookingCode" 
        loading={loading}
        pagination={{ pageSize: 20 }}
        className="border border-cream-200 rounded-xl overflow-hidden"
        rowClassName="hover:bg-cream-50"
      />
    </div>
  );
}
