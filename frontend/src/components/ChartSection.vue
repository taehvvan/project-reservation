<template>
    <div class="chart-section">
      <h3>호텔 매출 차트</h3>
  
      <div v-if="chart">
        <!-- 일일/주간/월간/연간 탭 -->
        <div class="tab-buttons">
          <button v-for="tab in tabs" 
                  :key="tab" 
                  :class="{ active: currentTab === tab }"
                  @click="currentTab = tab">
            {{ tab }}
          </button>
        </div>
  
        <!-- 현재 탭에 따른 차트 표시 -->
        <Doughnut :data="chartData" :options="chartOptions" />
      </div>
      <div v-else>
        <p>차트 데이터가 없습니다.</p>
      </div>
    </div>
  </template>
  
  <script setup>
  import { ref, computed } from 'vue'
  import { Chart as ChartJS, Title, Tooltip, Legend, ArcElement } from 'chart.js'
  import { Doughnut } from 'vue-chartjs'
  
  ChartJS.register(Title, Tooltip, Legend, ArcElement)
  
  const props = defineProps({
    chart: {
      type: Object,
      default: () => ({
        daily: { labels: [], sales: [], occupancy: [] },
        weekly: { labels: [], sales: [], occupancy: [] },
        monthly: { labels: [], sales: [], occupancy: [] },
        yearly: { labels: [], sales: [], occupancy: [] }
      })
    }
  })
  
  const tabs = ['daily', 'weekly', 'monthly', 'yearly']
  const currentTab = ref('daily')
  
  const chartData = computed(() => {
    const period = props.chart?.[currentTab.value] || { labels: [], sales: [] }
    return {
      labels: period.labels,
      datasets: [
        {
          label: '매출',
          data: period.sales,
          backgroundColor: ['#4e73df', '#1cc88a', '#36b9cc', '#f6c23e', '#e74a3b']
        }
      ]
    }
  })
  
  const chartOptions = {
    responsive: true,
    plugins: {
      legend: { position: 'bottom' }
    }
  }
  </script>
  
  <style scoped>
  .chart-section {
    margin-top: 20px;
  }
  .tab-buttons {
    margin-bottom: 10px;
  }
  .tab-buttons button {
    margin-right: 8px;
    padding: 6px 12px;
    border: none;
    background: #e9ecef;
    cursor: pointer;
    border-radius: 4px;
  }
  .tab-buttons button.active {
    background: #4e73df;
    color: white;
  }
  </style>
  