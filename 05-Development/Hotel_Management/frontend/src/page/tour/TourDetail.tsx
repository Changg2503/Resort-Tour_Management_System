import { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { Spin, Typography, Tag, Table, Carousel, Alert } from 'antd';
import { 
  ArrowLeftOutlined, 
  ClockCircleOutlined, 
  EnvironmentOutlined, 
  TeamOutlined, 
  SafetyCertificateOutlined,
  CalendarOutlined,
  CloudOutlined,
  PushpinOutlined
} from '@ant-design/icons';
import Button from '../../components/ui/Button';
import { Loading } from '../../components/ui/Feedback';
import tourService from '../../services/tourService';
import type { TourResponse, DepartureItem } from '../../types';
import BookTourModal from '../../components/tour/BookTourModal';
import ReviewForm from '../../components/tour/ReviewForm';

const { Title, Paragraph } = Typography;

export default function TourDetail() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [tour, setTour] = useState<TourResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [modalVisible, setModalVisible] = useState(false);
  const [selectedDeparture, setSelectedDeparture] = useState<DepartureItem | null>(null);

  useEffect(() => {
    if (id) {
      fetchTourDetail(id);
    }
  }, [id]);

  const fetchTourDetail = async (tourId: string) => {
    setLoading(true);
    try {
      const data = await tourService.getTourDetail(tourId);
      setTour(data);
    } catch (error) {
      console.error('Error fetching tour details', error);
    } finally {
      setLoading(false);
    }
  };

  const handleBook = (departure: DepartureItem) => {
    setSelectedDeparture(departure);
    setModalVisible(true);
  };

  if (loading) {
    return (
      <div className="min-h-[60vh] flex items-center justify-center bg-cream-50">
        <Loading label="Đang tải thông tin tour..." />
      </div>
    );
  }

  if (!tour) {
    return (
      <div className="min-h-[60vh] flex flex-col items-center justify-center bg-cream-50">
        <Title level={3} className="!text-navy-900">Không tìm thấy thông tin tour</Title>
        <Button variant="outline" onClick={() => navigate('/tours')}>Quay lại danh sách</Button>
      </div>
    );
  }

  const images = tour.images && tour.images.length > 0 
    ? tour.images 
    : [{ id: '1', imageUrl: 'https://images.unsplash.com/photo-1469854523086-cc02fe5d8800?auto=format&fit=crop&w=1600&q=80', caption: 'Default Image' }];

  const columns = [
    {
      title: 'Ngày khởi hành',
      dataIndex: 'departureDate',
      key: 'departureDate',
      render: (text: string) => <span className="font-bold text-navy-900">{text}</span>,
    },
    {
      title: 'Giờ',
      dataIndex: 'departureTime',
      key: 'departureTime',
      render: (text: string) => <span className="text-ink-600">{text}</span>,
    },
    {
      title: 'Số chỗ',
      key: 'seats',
      render: (_: any, record: DepartureItem) => (
        <span className="text-ink-600 font-medium">{record.bookedSeats} / {record.capacity}</span>
      ),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      render: (status: string) => {
        let color = 'default';
        if (status === 'SCHEDULED') color = 'blue';
        if (status === 'CONFIRMED') color = 'green';
        if (status === 'CANCELLED') color = 'red';
        if (status === 'COMPLETED') color = 'purple';
        return <Tag color={color} className="font-semibold">{status}</Tag>;
      },
    },
    {
      title: 'Hành động',
      key: 'action',
      render: (_: any, record: DepartureItem) => (
        <Button 
          variant="dark" 
          size="sm"
          disabled={record.status !== 'SCHEDULED' && record.status !== 'CONFIRMED' || record.bookedSeats >= record.capacity}
          onClick={() => handleBook(record)}
        >
          Đặt chỗ
        </Button>
      ),
    },
  ];

  return (
    <div className="bg-cream-50 min-h-screen pb-16">
      {/* Slider / Carousel Header */}
      <div className="relative h-[65vh] min-h-[500px] w-full bg-navy-900">
        <Carousel autoplay effect="fade" className="h-full">
          {images.map(img => (
            <div key={img.id} className="h-[65vh] min-h-[500px] w-full relative">
              <img src={img.imageUrl} alt={img.caption || tour.name} className="w-full h-full object-cover opacity-60" />
            </div>
          ))}
        </Carousel>
        <div className="absolute inset-0 bg-gradient-to-t from-navy-900 via-transparent to-transparent"></div>
        <div className="absolute bottom-0 left-0 w-full p-8 md:p-16">
          <div className="container-page">
            <p className="eyebrow text-gold-500 mb-2">Chi Tiết Hành Trình</p>
            <h1 className="text-4xl md:text-5xl font-black text-white mb-6 drop-shadow-lg">{tour.name}</h1>
            <div className="flex flex-wrap gap-4 text-cream-50 text-sm md:text-base font-medium">
              <span className="flex items-center bg-white/10 px-4 py-2 rounded-full backdrop-blur-md border border-white/20">
                <ClockCircleOutlined className="mr-2 text-gold-400" /> {tour.durationHours} giờ
              </span>
              <span className="flex items-center bg-white/10 px-4 py-2 rounded-full backdrop-blur-md border border-white/20">
                <EnvironmentOutlined className="mr-2 text-gold-400" /> {tour.meetingPoint || 'Đang cập nhật'}
              </span>
              <span className="flex items-center bg-gold-500/20 px-4 py-2 rounded-full backdrop-blur-md border border-gold-500/40 text-gold-400 font-bold">
                {tour.pricePerPerson.toLocaleString()} ₫ / người
              </span>
            </div>
          </div>
        </div>
        <button 
          onClick={() => navigate('/tours')}
          className="absolute top-6 left-6 md:top-8 md:left-8 flex items-center justify-center w-12 h-12 rounded-full bg-navy-900/40 text-white hover:bg-gold-500 hover:text-navy-900 transition-colors backdrop-blur-md border border-white/20"
        >
          <ArrowLeftOutlined className="text-xl" />
        </button>
      </div>

      <div className="container-page mt-12 grid grid-cols-1 lg:grid-cols-3 gap-12">
        {/* Left Column: Details */}
        <div className="lg:col-span-2 space-y-12">
          
          {/* Thông tin chung */}
          <section>
            <p className="eyebrow text-gold-600 mb-2">Tổng quan</p>
            <h2 className="text-3xl font-bold text-navy-900 mb-6">Mô tả Tour</h2>
            <Paragraph className="text-ink-600 text-lg leading-relaxed whitespace-pre-line">
              {tour.description || 'Chưa có thông tin mô tả chi tiết.'}
            </Paragraph>
          </section>

          {/* Hành trình */}
          <section>
            <p className="eyebrow text-gold-600 mb-2">Chi tiết</p>
            <h2 className="text-3xl font-bold text-navy-900 mb-6">Hành trình (Itinerary)</h2>
            <div className="bg-white p-8 rounded-2xl shadow-card border border-cream-200 text-ink-600 text-base leading-relaxed whitespace-pre-line">
              {tour.itinerary || 'Chưa có thông tin hành trình.'}
            </div>
          </section>

          {/* Vị trí & Thời tiết (Mock Widgets) */}
          <section className="grid grid-cols-1 md:grid-cols-2 gap-8">
            <div className="bg-white rounded-2xl shadow-card overflow-hidden border border-cream-200">
              <div className="p-4 bg-navy-900 text-white flex items-center">
                <PushpinOutlined className="mr-2 text-gold-400 text-lg" /> 
                <span className="font-bold tracking-wide">Bản Đồ Vị Trí</span>
              </div>
              <div className="h-48 bg-cream-200 w-full relative">
                {/* Giả lập iframe Google Maps */}
                <iframe 
                  src="https://www.google.com/maps/embed?pb=!1m18!1m12!1m3!1d3919.4241674197214!2d106.69837941526027!3d10.77878846208836!2m3!1f0!2f0!3f0!3m2!1i1024!2i768!4f13.1!3m3!1m2!1s0x0%3A0x0!2zMTDCsDQ2JzQzLjYiTiAxMDbCsDQyJzAxLjQiRQ!5e0!3m2!1sen!2s!4v1628151234567!5m2!1sen!2s" 
                  width="100%" 
                  height="100%" 
                  style={{ border: 0 }} 
                  loading="lazy"
                  title="Map"
                ></iframe>
              </div>
            </div>

            <div className="bg-white rounded-2xl shadow-card overflow-hidden border border-cream-200">
              <div className="p-4 bg-navy-900 text-white flex items-center">
                <CloudOutlined className="mr-2 text-gold-400 text-lg" /> 
                <span className="font-bold tracking-wide">Dự Báo Thời Tiết</span>
              </div>
              <div className="p-6 flex items-center justify-between h-48">
                <div>
                  <div className="text-4xl font-light text-navy-900">28°C</div>
                  <div className="text-ink-400 mt-1">Nắng nhẹ, Không mưa</div>
                  <div className="text-sm font-semibold text-gold-600 mt-3">Ngày mai: 29°C</div>
                </div>
                <img src="https://cdn-icons-png.flaticon.com/512/1163/1163661.png" alt="Sunny" className="w-20 opacity-80" />
              </div>
            </div>
          </section>

          {/* Thông tin quan trọng */}
          <section className="bg-navy-900 text-cream-50 p-8 rounded-2xl shadow-card">
            <h2 className="text-2xl font-bold text-white mb-8 border-b border-navy-700 pb-4">Thông tin quan trọng</h2>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-8">
              <div className="flex items-start">
                <SafetyCertificateOutlined className="text-3xl text-gold-500 mr-4" />
                <div>
                  <h4 className="font-bold text-white text-lg">Cảnh báo an toàn</h4>
                  <p className="text-cream-200/80 mt-2 text-sm">{tour.safetyWarning || 'Không có cảnh báo.'}</p>
                </div>
              </div>
              <div className="flex items-start">
                <SafetyCertificateOutlined className="text-3xl text-gold-500 mr-4" />
                <div>
                  <h4 className="font-bold text-white text-lg">Bảo hiểm</h4>
                  <p className="text-cream-200/80 mt-2 text-sm">{tour.insuranceInfo || 'Đang cập nhật.'}</p>
                </div>
              </div>
              <div className="flex items-start md:col-span-2">
                <TeamOutlined className="text-3xl text-gold-500 mr-4" />
                <div>
                  <h4 className="font-bold text-white text-lg">Chính sách hoàn tiền</h4>
                  <p className="text-cream-200/80 mt-2 text-sm">{tour.refundPolicy || 'Không hoàn tiền.'}</p>
                </div>
              </div>
            </div>
          </section>

          <section>
            <p className="eyebrow text-gold-600 mb-2">Góp ý</p>
            <h2 className="text-3xl font-bold text-navy-900 mb-6">Đánh giá từ khách hàng</h2>
            <ReviewForm tourId={tour.id} onSuccess={() => {}} />
          </section>
        </div>

        {/* Right Column: Booking & Departures */}
        <div className="lg:col-span-1">
          <div className="sticky top-24 bg-white p-8 rounded-2xl shadow-card border border-gold-200/50 relative overflow-hidden">
            <div className="absolute top-0 left-0 w-full h-1 bg-gradient-to-r from-gold-400 to-gold-600"></div>
            
            <h3 className="text-2xl font-bold text-navy-900 mb-6 flex items-center">
              <CalendarOutlined className="mr-3 text-gold-500" /> Lịch khởi hành
            </h3>
            
            {!tour.departures || tour.departures.length === 0 ? (
              <Alert 
                message={<span className="font-bold text-navy-900">Chưa có lịch khởi hành</span>}
                description={<span className="text-ink-600">Tour này hiện chưa có lịch trình nào được mở bán.</span>}
                type="warning" 
                showIcon 
                className="bg-cream-100 border-cream-300"
              />
            ) : (
              <Table 
                dataSource={tour.departures} 
                columns={columns} 
                rowKey="id" 
                pagination={false} 
                size="middle"
                className="overflow-x-auto"
                rowClassName="hover:bg-cream-50"
              />
            )}
          </div>
        </div>
      </div>

      <BookTourModal 
        visible={modalVisible}
        onCancel={() => setModalVisible(false)}
        lichKhoiHanhId={selectedDeparture?.id || null}
        departureDate={selectedDeparture ? `${selectedDeparture.departureDate} ${selectedDeparture.departureTime}` : undefined}
        maxCapacity={selectedDeparture ? selectedDeparture.capacity - selectedDeparture.bookedSeats : undefined}
      />
    </div>
  );
}
