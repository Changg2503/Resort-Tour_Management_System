import { ArrowRight, CalendarCheck, ChefHat, Diamond } from 'lucide-react';
import { Link } from 'react-router-dom';
import PATH from '@/configs/path';
import { RESTAURANT_PROFILE } from '@/constants/restaurant.constant';

/** Trang giới thiệu trải nghiệm ẩm thực Hải Vân.
 * @trace UC11, UC12
 */

const TIMELINE = [
  ['Buổi sáng', 'Khi ngày mới bắt đầu', 'Ngày mới tại Hải Vân bắt đầu bằng hương cà phê ấm, những món ăn vừa được chuẩn bị và ánh nắng dịu dàng trải khắp không gian. Một bữa sáng thong thả là cách đẹp nhất để mở đầu kỳ nghỉ.'],
  ['Buổi trưa', 'Hương vị của sự thư thái', 'Khi nắng lên cao, bữa trưa trở thành khoảng dừng nhẹ nhàng giữa những trải nghiệm nghỉ dưỡng. Những món ăn tươi ngon, thanh vị và không gian thoáng đãng mang đến cảm giác dễ chịu, không vội vã.'],
  ['Hoàng hôn', 'Khoảnh khắc dành cho nhau', 'Khi bầu trời chuyển sang sắc vàng ấm, Hải Vân khoác lên mình một vẻ đẹp khác. Đó là thời điểm dành cho những cuộc trò chuyện dài hơn và những phút giây bên người thương.'],
  ['Buổi tối', 'Dư vị còn đọng lại', 'Dưới ánh đèn ấm áp, mỗi bàn ăn trở thành một không gian riêng tư. Một món ăn được chuẩn bị chỉn chu, một ly vang được nâng lên, và những câu chuyện tiếp tục kéo dài trong không khí yên bình của khu nghỉ dưỡng.'],
] as const;

const EXPERIENCES = [
  ['Tinh hoa từ biển cả', 'Vị ngọt tự nhiên của hải sản tươi, được nâng niu bằng những phương pháp chế biến tinh tế để giữ trọn hơi thở đại dương.', 'https://th.bing.com/th/id/OIP.8CsD15GWh2ZKdrHwzfxFfgHaEk?w=266&h=180&c=7&r=0&o=7&dpr=1.3&pid=1.7&rm=3'],
  ['Căn bếp của sự tận tâm', 'Phía sau mỗi món ăn là những đôi tay tỉ mỉ, sự am hiểu nguyên liệu và niềm vui khi tạo nên một trải nghiệm trọn vẹn.', 'https://dynamic-media-cdn.tripadvisor.com/media/photo-o/04/bc/3d/a9/c-taste.jpg?w=600&h=-1&s=1'],
  ['Hương vị quê nhà', 'Những món ăn thân thuộc được kể lại bằng ngôn ngữ ẩm thực hiện đại, giữ nguyên cảm giác gần gũi trong từng hương vị.', 'https://statics.vinpearl.com/mi-quang-da-nang-10_1629273790.jpg'],
  ['Nghệ thuật thưởng thức', 'Từ cách trình bày đến sự kết hợp của hương thơm, màu sắc và kết cấu, mỗi món ăn là một lời mời khám phá.', 'https://cdn.sanity.io/images/ft2cahhe/production/e05740da85a9a8d511ab2b68f9da60c0062f0e5c-1600x1067.jpg?fit=max&auto=format&w=384&q=75'],
  ['Bữa tối bên ánh đèn', 'Không gian dịu dàng, những cuộc trò chuyện không vội và bữa tối được chuẩn bị dành riêng cho những khoảnh khắc đáng nhớ.', 'https://dynamic-media-cdn.tripadvisor.com/media/photo-o/04/32/c2/a1/jade-marina-resort-hotel.jpg?w=1200&h=-1&s=1'],
  ['Dư vị của kỳ nghỉ', 'Một thức uống yêu thích, một góc ngồi bình yên và cảm giác thư thái khiến người ta muốn nán lại thêm đôi chút.', 'https://images.unsplash.com/photo-1514362545857-3bc16c4c7d1b?auto=format&fit=crop&w=900&q=85'],
] as const;

const DISCOVERY_DETAILS = [
  ['Địa điểm', 'Trong khuôn viên resort'],
  ['Phong cách', 'Ẩm thực Việt Nam và quốc tế'],
  ['Trải nghiệm', 'À la carte, dùng bữa gia đình, tiệc riêng'],
  ['Không gian', 'Nhà hàng sang trọng, ấm cúng'],
  ['Giờ phục vụ', '24/7 Xuyên suốt kì nghỉ của bạn'],
] as const;

const SHARING_CARDS = [
  {
    title: 'Bữa ăn ngon hơn khi có nhau',
    label: 'BÀN ĂN CỦA NHỮNG CUỘC SUM VẦY',
    image: 'https://images.unsplash.com/photo-1529543544282-ea669407fca3?auto=format&fit=crop&w=1300&q=85',
    description: 'Có những cuộc gặp gỡ không cần một lý do đặc biệt. Tại Hải Vân, từng chiếc bàn được sắp đặt để thực khách tận hưởng sự thoải mái, riêng tư và niềm vui được quây quần bên những người quan trọng.',
    link: PATH.RESTAURANT_MENU,
    action: 'KHÁM PHÁ KHÔNG GIAN',
  },
  {
    title: 'Nơi những dịp đặc biệt trở nên đáng nhớ',
    label: 'TIỆC RIÊNG VÀ NHỮNG DỊP ĐẶC BIỆT',
    image: 'https://images.unsplash.com/photo-1519167758481-83f550bb49b3?auto=format&fit=crop&w=1300&q=85',
    description: 'Từ một bữa tối kỷ niệm thân mật đến những buổi tiệc sum họp, Hải Vân mang đến không gian xứng đáng với ý nghĩa của từng sự kiện — trang trọng nhưng không xa cách.',
    link: PATH.RESTAURANT_RESERVATION,
    action: 'TÌM HIỂU DỊCH VỤ',
  },
] as const;

export default function RestaurantLandingPage() {
  return (
    <main className="overflow-hidden bg-[#F8F5EE] text-[#302719]">
      <section className="relative isolate h-80 overflow-hidden bg-[#2B2115]">
        <img src={RESTAURANT_PROFILE.heroImage} alt="Không gian ẩm thực sang trọng tại Nhà hàng Hải Vân" className="absolute inset-0 -z-20 h-full w-full object-cover" fetchPriority="high" />
        <div className="absolute inset-0 -z-10 bg-linear-to-r from-black/70 via-black/35 to-black/15" />
        <div className="container-page max-w-[1120px] flex h-full items-center justify-center py-16 text-center">
          <div className="max-w-2xl animate-fade-up text-white">
            <h1 className="mt-3 text-4xl leading-tight text-white sm:text-5xl">Hải Vân – Hành trình của những hương vị tinh tế</h1>
            <p className="mx-auto mt-3 max-w-xl text-sm leading-6 text-white/85 sm:text-base">Nơi tinh hoa ẩm thực hòa quyện cùng vẻ đẹp thiên nhiên, mang đến những khoảnh khắc đáng nhớ trong từng bữa ăn.</p>
            <div className="mt-5 flex flex-wrap justify-center gap-3">
              <Link to={PATH.RESTAURANT_MENU} className="btn-cta bg-[#B58A42] px-5 py-2.5 text-sm hover:bg-[#8f6c32]">Khám phá thực đơn <ArrowRight size={16} /></Link>
              <Link to={PATH.RESTAURANT_RESERVATION} className="btn-ghost-light px-5 py-2.5 text-sm">Đặt bàn <CalendarCheck size={16} /></Link>
            </div>
          </div>
        </div>
      </section>

      <section className="container-page max-w-[1120px] grid gap-8 py-16 lg:grid-cols-[0.9fr_1.1fr] lg:items-center lg:gap-14 lg:py-20">
        <div className="animate-fade-up max-w-xl">
          <div className="mb-7 h-px w-16 bg-[#B58A42]" />
          <p className="eyebrow text-[#8f6c32]">DINING AT HAI VAN</p>
          <h2 className="mt-4 text-4xl leading-[1.08] text-[#2B2115] sm:text-5xl">Nơi hương vị hòa cùng nhịp thở thiên nhiên</h2>
          <div className="mt-6 space-y-4 text-sm leading-7 text-[#625543] sm:text-base">
            <p>Ẩn mình giữa không gian yên bình của khu nghỉ dưỡng, Nhà hàng Hải Vân mở ra một hành trình ẩm thực được kể bằng hương vị, cảnh sắc và những khoảnh khắc sum vầy.</p>
            <p>Ở đây, mỗi bữa ăn là một khoảng thời gian để chậm lại — từ buổi sáng đón nắng đầu ngày đến buổi tối khi ánh đèn dịu dàng phủ lên từng bàn tiệc.</p>
            <p>Từ nguyên liệu tươi ngon được lựa chọn cẩn thận đến cách chế biến tôn trọng hương vị nguyên bản, Hải Vân mang đến trải nghiệm vừa tinh tế, vừa thân thuộc.</p>
          </div>
          <p className="mt-6 border-l border-[#B58A42] pl-5 font-serif text-lg italic leading-7 text-[#454838]">Dùng bữa tại nhà hàng, bữa tối riêng tư, tiệc gia đình và những sự kiện được chuẩn bị với sự chăm chút.</p>
        </div>
        <div className="relative min-h-[24rem] lg:min-h-[32rem]">
          <img src={RESTAURANT_PROFILE.signatureImage} alt="Món ăn được trình bày tinh tế tại Hải Vân" className="h-full min-h-[24rem] w-full object-cover lg:min-h-[32rem]" loading="lazy" />
          <div className="absolute bottom-4 left-4 border border-white/70 px-3 py-2 text-[10px] tracking-[0.2em] text-white">HAI VAN · RESORT DINING</div>
        </div>
      </section>

      <section className="bg-white py-16 sm:py-20">
        <div className="container-page max-w-[1120px]">
          <p className="text-center text-xs font-semibold tracking-[0.3em] text-[#8f6c32]">ĐIỂM ĐẾN ẨM THỰC</p>
          <h2 className="mx-auto mt-3 max-w-2xl text-center text-3xl text-[#2B2115] sm:text-5xl">Khám phá Nhà hàng Hải Vân</h2>
          <div className="mt-10 grid gap-8 lg:grid-cols-[1fr_0.9fr] lg:items-center lg:gap-12">
            <img src={RESTAURANT_PROFILE.spaceImage} alt="Không gian nhà hàng Hải Vân với chất liệu gỗ và ánh sáng tự nhiên" className="aspect-[4/5] w-full object-cover" loading="lazy" />
            <div className="border border-[#B58A42] p-2">
              <div className="border border-[#B58A42]/60 bg-[#F8F5EE] p-5 sm:p-7">
                <p className="text-sm tracking-[0.2em] text-[#8f6c32]">01 — HAI VAN RESTAURANT</p>
                <h3 className="mt-4 text-3xl text-[#2B2115]">Nhà hàng Hải Vân</h3>
                <p className="mt-4 text-sm leading-7 text-[#625543] sm:text-base">Bước qua cánh cửa Hải Vân, thực khách được chào đón bởi một không gian nơi kiến trúc thanh lịch hòa quyện cùng vẻ đẹp của thiên nhiên.</p>
                <p className="mt-3 text-sm leading-7 text-[#625543] sm:text-base">Thực đơn là cuộc gặp gỡ giữa tinh hoa ẩm thực Việt Nam, sản vật địa phương và những cảm hứng quốc tế — được chuẩn bị bằng sự chỉn chu, nhưng vẫn giữ tinh thần mộc mạc.</p>
                <dl className="mt-6 border-t border-[#B58A42]/40">
                  {DISCOVERY_DETAILS.map(([term, detail]) => <div key={term} className="grid grid-cols-[6.5rem_1fr] gap-3 border-b border-dotted border-[#B58A42]/50 py-3 text-sm"><dt className="font-semibold text-[#454838]">{term}</dt><dd className="text-[#625543]">{detail}</dd></div>)}
                </dl>
                <div className="mt-5 flex flex-wrap gap-x-3 gap-y-2 text-xs tracking-wide text-[#8f6c32]">Hải sản tươi ngon <Diamond size={10} fill="currentColor" /> Đặc sản địa phương <Diamond size={10} fill="currentColor" /> Ẩm thực tinh tế</div>
                <Link to={PATH.RESTAURANT_MENU} className="btn-cta mt-6 bg-[#B58A42] px-5 py-2.5 text-sm hover:bg-[#8f6c32]">KHÁM PHÁ THỰC ĐƠN <ArrowRight size={16} /></Link>
              </div>
            </div>
          </div>
        </div>
      </section>

      <section className="bg-[#2B2115] py-16 text-[#F8F5EE] sm:py-20">
        <div className="container-page max-w-[1120px] grid gap-10 lg:grid-cols-[0.75fr_1.25fr] lg:items-center lg:gap-16">
          <div className="relative mx-auto w-full max-w-md">
            <div className="absolute -bottom-4 -right-4 h-full w-full border border-[#B58A42]" />
            <img src={RESTAURANT_PROFILE.heroImage} alt="Không gian nhà hàng Hải Vân trong khu nghỉ dưỡng" className="relative aspect-[3/4] w-full object-cover" loading="lazy" />
          </div>
          <div>
            <p className="eyebrow text-[#D8B779]">A DAY AT HAI VAN</p>
            <h2 className="mt-4 text-3xl leading-tight text-[#F8F5EE] sm:text-5xl">Một ngày, muôn khoảnh khắc đáng nhớ</h2>
            <div className="mt-8 border-l border-[#B58A42] pl-6 sm:pl-8">
              {TIMELINE.map(([time, title, description]) => <article key={time} className="relative pb-8 last:pb-0"><span className="absolute -left-[1.65rem] top-1 h-2.5 w-2.5 rotate-45 border border-[#D8B779] bg-[#2B2115] sm:-left-[2.15rem]" /><p className="text-xs tracking-[0.2em] text-[#D8B779]">{time}</p><h3 className="mt-2 text-xl text-[#F8F5EE]">{title}</h3><p className="mt-2 max-w-2xl text-sm leading-7 text-[#E7DCCB]/75 sm:text-base">{description}</p></article>)}
            </div>
          </div>
        </div>
      </section>

      <section className="bg-[#F8F5EE] py-12 sm:py-16">
        <div className="container-page max-w-[1120px]">
          <div className="mx-auto max-w-2xl text-center">
            <p className="eyebrow text-[#8f6c32]">NHỮNG KHOẢNH KHẮC ĐỂ SẺ CHIA</p>
            <h2 className="mt-3 text-3xl text-[#2B2115] sm:text-5xl">Nơi hương vị kết nối những khoảnh khắc</h2>
            <p className="mx-auto mt-4 max-w-xl text-sm leading-7 text-[#625543] sm:text-base">Từ những bữa ăn sum vầy đến các dịp đặc biệt, Hải Vân chuẩn bị không gian để mỗi câu chuyện được sẻ chia trọn vẹn.</p>
          </div>
          <div className="mt-10 grid items-stretch gap-6 lg:grid-cols-2">
            {SHARING_CARDS.map((card) => (
              <article key={card.title} className="flex h-full flex-col bg-white">
                <img src={card.image} alt={card.title} className="aspect-[16/10] w-full object-cover" loading="lazy" />
                <div className="flex flex-1 flex-col border-x border-b border-[#B58A42] p-5 sm:p-7">
                  <p className="text-xs tracking-[0.2em] text-[#8f6c32]">{card.label}</p>
                  <h3 className="mt-3 text-2xl text-[#2B2115]">{card.title}</h3>
                  <p className="mt-4 flex-1 text-sm leading-7 text-[#625543] sm:text-base">{card.description}</p>
                  <Link to={card.link} className="link-explore mt-6 text-base text-[#8f6c32]">{card.action} <ArrowRight size={16} /></Link>
                </div>
              </article>
            ))}
          </div>
        </div>
      </section>

      <section className="bg-[#F1E8D8] py-16 sm:py-20"><div className="container-page max-w-[1120px]"><div className="mx-auto max-w-2xl text-center"><p className="text-xs font-semibold tracking-[0.3em] text-[#8f6c32]">TRẢI NGHIỆM ĐẶC TRƯNG</p><h2 className="mt-3 text-3xl text-[#2B2115] sm:text-5xl">Sáu lát cắt nhỏ của một hành trình ẩm thực đáng nhớ</h2></div><div className="mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">{EXPERIENCES.map(([title, description, image], index) => <article key={title} className="group bg-[#F8F5EE] p-2"><img src={image} alt={title} className="aspect-[4/3] w-full object-cover transition duration-700 group-hover:scale-[1.02]" loading="lazy" /><div className="p-4"><p className="text-xs tracking-[0.2em] text-[#8f6c32]">0{index + 1}</p><h3 className="mt-2 text-xl text-[#2B2115]">{title}</h3><div className="my-3 h-px w-8 bg-[#B58A42]" /><p className="text-sm leading-6 text-[#625543]">{description}</p></div></article>)}</div></div></section>

      <section className="relative isolate overflow-hidden bg-[#2B2115] py-20 text-center text-[#F8F5EE] sm:py-28"><img src={RESTAURANT_PROFILE.spaceImage} alt="Không gian ấm cúng của Nhà hàng Hải Vân" className="absolute inset-0 -z-10 h-full w-full object-cover opacity-25" loading="lazy" /><div className="absolute inset-0 -z-10 bg-[#2B2115]/55" /><div className="container-page max-w-[1120px]"><ChefHat className="mx-auto text-[#D8B779]" size={24} /><h2 className="mx-auto mt-4 max-w-3xl text-3xl leading-tight text-[#F8F5EE] sm:text-5xl">Một bàn ăn đang chờ, một câu chuyện sắp bắt đầu</h2><p className="mx-auto mt-5 max-w-2xl whitespace-pre-line text-sm leading-7 text-[#E7DCCB]/85 sm:text-base">Giữa nhịp sống nhiều vội vã, đôi khi điều ta cần chỉ là một bữa ăn thật ngon, một không gian dễ chịu và những người thân yêu ở bên cạnh.{`\n\n`}Hãy để Hải Vân trở thành một phần trong những ký ức đẹp của kỳ nghỉ.</p><div className="mt-7 flex flex-wrap justify-center gap-3"><Link to={PATH.RESTAURANT_RESERVATION} className="btn-cta bg-[#B58A42] px-5 py-2.5 text-sm hover:bg-[#8f6c32]"><CalendarCheck size={16} /> ĐẶT BÀN TẠI HẢI VÂN</Link><Link to={PATH.RESTAURANT_MENU} className="btn-ghost-light px-5 py-2.5 text-sm">KHÁM PHÁ THỰC ĐƠN <ArrowRight size={16} /></Link></div></div></section>

    </main>
  );
}
