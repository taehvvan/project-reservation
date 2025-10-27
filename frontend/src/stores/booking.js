import { defineStore } from 'pinia'
import { toRaw } from 'vue'
import axios from 'axios'

export const useBookingStore = defineStore('booking', {
  state: () => ({
    search: JSON.parse(localStorage.getItem('booking_search') || '{}'),
    hotel: JSON.parse(localStorage.getItem('booking_hotel') || 'null') || null,
    room: JSON.parse(localStorage.getItem('booking_room') || 'null') || null,
    reservationId: null,

    // ✅ 날짜 복원 (string → Date)
    checkIn: localStorage.getItem('booking_checkIn')
      ? new Date(localStorage.getItem('booking_checkIn'))
      : null,
    checkout: localStorage.getItem('booking_checkout')
      ? new Date(localStorage.getItem('booking_checkout'))
      : null,

    // ✅ guests, rooms 기본값 보정
    guests: localStorage.getItem('booking_guests')
      ? Number(localStorage.getItem('booking_guests'))
      : 1,
    rooms: localStorage.getItem('booking_rooms')
      ? Number(localStorage.getItem('booking_rooms'))
      : 1,
  }),

  actions: {
    /**
     * ✅ 예약 상세 정보 저장
     */
    setBookingDetails(details) {
      this.hotel = details.hotel
      this.room = details.room
      this.checkIn = details.checkIn ? new Date(details.checkIn) : null
      this.checkout = details.checkout ? new Date(details.checkout) : null
      this.guests = Number(details.guests) || 1
      this.rooms = Number(details.rooms) || 1

      // ✅ hId / rId 명시적으로 저장
      if (details.hId) this.hId = details.hId
      if (details.rId) this.rId = details.rId

      // ✅ KST 기준 날짜 저장 함수
      const toLocalDateString = (date) => {
        if (!date) return ''
        const offset = date.getTimezoneOffset() * 60000
        return new Date(date - offset).toISOString().split('T')[0]
      }

      localStorage.setItem('booking_hotel', JSON.stringify(this.hotel))
      localStorage.setItem('booking_room', JSON.stringify(this.room))
      localStorage.setItem(
        'booking_checkIn',
        this.checkIn ? toLocalDateString(this.checkIn) : ''
      )
      localStorage.setItem(
        'booking_checkout',
        this.checkout ? toLocalDateString(this.checkout) : ''
      )
      localStorage.setItem('booking_guests', this.guests)
      localStorage.setItem('booking_rooms', this.rooms)

      // ✅ 로컬스토리지에 hId / rId 추가 저장
      if (this.hId) localStorage.setItem('booking_hId', this.hId)
      if (this.rId) localStorage.setItem('booking_rId', this.rId)

      sessionStorage.setItem('bookingState', JSON.stringify(this.$state))
      console.log('✅ 예약 정보 저장 완료:', this.hotel, this.room)
    },

    /**
     * ✅ 검색 및 숙소 선택 정보 저장
     */
    setBooking(search, hotel, room) {
      this.search = search
      this.hotel = toRaw(hotel)
      this.room = room

      localStorage.setItem('booking_search', JSON.stringify(search))
      localStorage.setItem('booking_hotel', JSON.stringify(hotel))
      localStorage.setItem('booking_room', JSON.stringify(room))

      console.log('✅ Booking set:', this.search, this.hotel, this.room)
    },

    /**
     * ✅ 예약 ID 설정
     */
    setReservationId(id) {
      this.reservationId = id
      console.log('✅ Reservation ID set:', id)
    },

    /**
     * ✅ 예약 정보 전체 초기화
     */
    clearBooking() {
      this.search = {}
      this.hotel = null
      this.room = null
      this.reservationId = null
      this.checkIn = null
      this.checkout = null
      this.guests = 1
      this.rooms = 1

      localStorage.removeItem('booking_search')
      localStorage.removeItem('booking_hotel')
      localStorage.removeItem('booking_room')
      localStorage.removeItem('booking_checkIn')
      localStorage.removeItem('booking_checkout')
      localStorage.removeItem('booking_guests')
      localStorage.removeItem('booking_rooms')

      console.log('⚠️ 예약 정보 초기화 완료')
    },

    /**
     * ✅ 검색 정보만 제거
     */
    clearLocalStorage() {
      localStorage.removeItem('booking_search')
      localStorage.removeItem('booking_hotel')
      localStorage.removeItem('booking_room')
    },

    /**
     * ✅ 로컬스토리지에서 데이터 복구 (새로고침 시)
     */
    async fetchBookingDetails() {
      console.log('🔄 데이터 복구 시도 중...')

      // 이미 state에 데이터가 있으면 스킵
      if (this.hotel && this.room) {
        console.log('✅ State에 예약 데이터가 존재, 복구 스킵')
        return
      }

      const storedHotel = JSON.parse(localStorage.getItem('booking_hotel') || 'null')
      const storedRoom = JSON.parse(localStorage.getItem('booking_room') || 'null')
      const storedHid = localStorage.getItem('booking_hId')
      const storedRid = localStorage.getItem('booking_rId')

      // ✅ 데이터 유효성 검사
      if (!storedHotel || !storedHotel.hId || !storedRoom || !storedRoom.rId) {
        console.warn('⚠️ booking_hotel 또는 booking_room 정보가 비정상입니다. 초기화합니다.')
        this.clearBooking()
        throw new Error('로컬 예약 정보가 올바르지 않습니다.')
      }

      this.hId = storedHid || storedHotel.hId
      this.rId = storedRid || storedRoom.rId

      if (!localStorage.getItem('booking_checkIn') || !localStorage.getItem('booking_checkout')) {
        console.warn('⚠️ 체크인/체크아웃 정보 누락. 초기화합니다.')
        this.clearBooking()
        throw new Error('체크인/체크아웃 데이터가 없습니다.')
      }

      const hotelId = storedHotel.hId
      const roomId = storedRoom.rId

      try {
        console.log(`🌐 서버에서 예약 데이터 복구 요청 중... [hotel=${hotelId}, room=${roomId}]`)

        const [hotelResponse, roomResponse] = await Promise.all([
          axios.get(`${import.meta.env.VITE_APP_API_URL}/api/hotels/${hotelId}`),
          axios.get(`${import.meta.env.VITE_APP_API_URL}/api/rooms/${roomId}`)
        ])

        this.hotel = hotelResponse.data
        this.room = roomResponse.data

        this.checkIn = new Date(localStorage.getItem('booking_checkIn'))
        this.checkout = new Date(localStorage.getItem('booking_checkout'))
        this.guests = Number(localStorage.getItem('booking_guests')) || 1
        this.rooms = Number(localStorage.getItem('booking_rooms')) || 1

        localStorage.setItem('booking_hotel', JSON.stringify(this.hotel))
        localStorage.setItem('booking_room', JSON.stringify(this.room))

        console.log('✅ 예약 데이터 복구 완료:', this.hotel, this.room)
      } catch (error) {
        console.error('❌ 서버에서 예약 데이터를 불러오는 중 오류 발생:', error)
        this.clearBooking()
        throw error
      }
    }
  }
})