import { useState, useEffect } from 'react';
import { Table, Switch, message, Rate } from 'antd';
import { danhGiaService } from '../../services/danhGiaService';

// Mock Data vì backend chưa có GET /api/reviews
const mockReviews = [
  { id: '1', tourName: 'Tour Đảo Ngọc Phú Quốc', customer: 'Nguyễn Văn A', rating: 5, comment: 'Dịch vụ rất tốt, HDV nhiệt tình!', isVisible: true, date: '20-09-2026' },
  { id: '2', tourName: 'City Tour Sài Gòn', customer: 'Trần Thị B', rating: 3, comment: 'Tạm ổn nhưng đồ ăn hơi nguội.', isVisible: true, date: '19-09-2026' },
  { id: '3', tourName: 'Tour Vịnh Hạ Long', customer: 'Lê Văn C', rating: 1, comment: 'Chuyến đi tồi tệ, không như quảng cáo.', isVisible: false, date: '18-09-2026' },
];

export default function AdminTourReviews() {
  const [reviews, setReviews] = useState(mockReviews);
  const [loading, setLoading] = useState(false);

  // Giả lập load data
  useEffect(() => {
    setLoading(true);
    setTimeout(() => {
      setReviews(mockReviews);
      setLoading(false);
    }, 500);
  }, []);

  const handleToggleVisibility = async (id: string, checked: boolean) => {
    try {
      // Gọi API thực tế
      await danhGiaService.moderateReview(id, checked);
      message.success(`Đã ${checked ? 'hiển thị' : 'ẩn'} đánh giá thành công!`);
      
      // Update UI (mock)
      setReviews(prev => prev.map(r => r.id === id ? { ...r, isVisible: checked } : r));
    } catch (error: any) {
      message.error(error.message || 'Lỗi khi cập nhật đánh giá.');
    }
  };

  const columns = [
    {
      title: 'Khách hàng',
      dataIndex: 'customer',
      key: 'customer',
      render: (text: string) => <span className="font-semibold text-navy-900">{text}</span>,
    },
    {
      title: 'Tên Tour',
      dataIndex: 'tourName',
      key: 'tourName',
      render: (text: string) => <span className="text-ink-600">{text}</span>,
    },
    {
      title: 'Đánh giá',
      dataIndex: 'rating',
      key: 'rating',
      render: (rating: number) => <Rate disabled defaultValue={rating} className="text-gold-500 text-sm" />,
    },
    {
      title: 'Bình luận',
      dataIndex: 'comment',
      key: 'comment',
      width: '30%',
    },
    {
      title: 'Ngày',
      dataIndex: 'date',
      key: 'date',
    },
    {
      title: 'Hiển thị (Duyệt)',
      key: 'action',
      render: (_: any, record: any) => (
        <Switch 
          checked={record.isVisible} 
          onChange={(checked) => handleToggleVisibility(record.id, checked)}
          checkedChildren="Hiện"
          unCheckedChildren="Ẩn"
          className={record.isVisible ? 'bg-green-500' : 'bg-gray-400'}
        />
      ),
    },
  ];

  return (
    <div className="bg-white p-6 rounded-2xl shadow-soft">
      <div className="mb-8">
        <h2 className="text-2xl font-black text-navy-900">Quản Lý Đánh Giá (Tour Reviews)</h2>
        <p className="text-ink-400 mt-1">Duyệt hoặc ẩn các đánh giá của khách hàng về các chuyến đi.</p>
        <p className="text-gold-600 text-xs mt-2 italic">* Đang sử dụng dữ liệu giả lập vì API Backend chưa hỗ trợ GET list.</p>
      </div>

      <Table 
        columns={columns} 
        dataSource={reviews} 
        rowKey="id" 
        loading={loading}
        pagination={{ pageSize: 10 }}
        className="border border-cream-200 rounded-xl overflow-hidden"
        rowClassName="hover:bg-cream-50"
      />
    </div>
  );
}
