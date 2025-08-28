// 전역 변수
let currentPoll = null;
let selectedOption = null;
let updateInterval = null;
let pollChart = null;
let stompClient = null;
let currentUsername = null;
let currentUserId = null;
let countdownInterval = null;
let currentUser = null;
let availableAvatars = [];
let uploadedImageUrl = null;

// API 기본 URL
const API_BASE = '/api/votes';

// 페이지 로드 시 초기화
document.addEventListener('DOMContentLoaded', function() {
    initializeUser();
    loadPolls();
    setupEventListeners();
    connectWebSocket();
});

// 이벤트 리스너 설정
function setupEventListeners() {
    // 투표 생성 폼
    document.getElementById('create-poll-form').addEventListener('submit', handleCreatePoll);
    
    // 이미지 파일 선택
    document.getElementById('poll-image').addEventListener('change', handleImageSelect);
}

// 투표 목록 로드
async function loadPolls() {
    try {
        showLoading('polls-container');
        const response = await fetch(`${API_BASE}/polls`);
        
        if (!response.ok) {
            throw new Error('투표 목록을 불러오는데 실패했습니다.');
        }
        
        const polls = await response.json();
        displayPolls(polls);
    } catch (error) {
        console.error('Error loading polls:', error);
        document.getElementById('polls-container').innerHTML = 
            `<div class="error">투표 목록을 불러오는데 실패했습니다: ${error.message}</div>`;
    }
}

// 투표 목록 표시
function displayPolls(polls) {
    const container = document.getElementById('polls-container');
    
    if (polls.length === 0) {
        container.innerHTML = `
            <div class="loading">
                <p>등록된 투표가 없습니다.</p>
                <p>새 투표를 생성해보세요!</p>
            </div>
        `;
        return;
    }
    
    container.innerHTML = polls.map(poll => {
        const totalVotes = poll.options ? poll.options.reduce((sum, opt) => sum + opt.voteCount, 0) : 0;
        
        return `
            <div class="poll-card" onclick="showPollDetail(${poll.id})">
                ${poll.imageUrl ? `<div class="poll-card-image"><img src="${poll.imageUrl}" alt="투표 이미지"></div>` : ''}
                <div class="poll-card-content">
                    <div class="poll-title">${poll.title}</div>
                    <div class="poll-description">${poll.description || '설명이 없습니다.'}</div>
                    <div class="poll-stats">
                        <span>총 ${totalVotes}표</span>
                        <span>${poll.options ? poll.options.length : 0}개 선택지</span>
                    </div>
                </div>
            </div>
        `;
    }).join('');
}

// 투표 상세 화면 표시
async function showPollDetail(pollId) {
    try {
        showLoading('poll-detail-container');
        showSection('poll-detail-section');
        
        const response = await fetch(`${API_BASE}/polls/${pollId}`);
        
        if (!response.ok) {
            throw new Error('투표 정보를 불러오는데 실패했습니다.');
        }
        
        currentPoll = await response.json();
        displayPollDetail(currentPoll);
        
        // 실시간 업데이트 시작
        startPolling(pollId);
        
    } catch (error) {
        console.error('Error loading poll detail:', error);
        document.getElementById('poll-detail-container').innerHTML = 
            `<div class="error">투표 정보를 불러오는데 실패했습니다: ${error.message}</div>`;
    }
}

// 투표 상세 내용 표시
function displayPollDetail(poll) {
    const container = document.getElementById('poll-detail-container');
    const totalVotes = poll.options.reduce((sum, opt) => sum + opt.voteCount, 0);
    
    container.innerHTML = `
        <div class="poll-detail">
            <h2>${poll.title}</h2>
            <p class="poll-description">${poll.description || ''}</p>
            ${poll.imageUrl ? `<img src="${poll.imageUrl}" alt="투표 이미지" class="poll-image">` : ''}
            <p class="poll-stats">총 ${totalVotes}표 참여</p>
            ${poll.endsAt ? `<div class="poll-timer" id="poll-timer" data-ends-at="${poll.endsAt}"></div>` : ''}
            
            <div class="poll-options" id="poll-options">
                ${poll.options.map(option => {
                    const percentage = totalVotes > 0 ? Math.round((option.voteCount / totalVotes) * 100) : 0;
                    return `
                        <div class="option-item" onclick="selectOption(${option.id})" data-option-id="${option.id}">
                            <div class="option-text">${option.text}</div>
                            <div class="option-bar">
                                <div class="option-progress" style="width: ${percentage}%"></div>
                            </div>
                            <div class="option-stats">
                                <span>${percentage}%</span>
                                <span>${option.voteCount}표</span>
                            </div>
                        </div>
                    `;
                }).join('')}
            </div>
            
            <button id="vote-btn" class="vote-btn" onclick="submitVote()" disabled>
                투표하기
            </button>
            
            <!-- 내보내기 버튼들 -->
            <div class="export-buttons">
                <button onclick="exportToPdf(${poll.id})" class="export-btn pdf-btn">
                    📄 PDF 다운로드
                </button>
                <button onclick="exportToExcel(${poll.id})" class="export-btn excel-btn">
                    📊 Excel 다운로드
                </button>
                <button onclick="exportChartImage()" class="export-btn image-btn">
                    🖼️ 차트 이미지 저장
                </button>
            </div>
            
            <div class="chart-container">
                <canvas id="poll-chart"></canvas>
            </div>
            
            <!-- 채팅 섹션 -->
            <div class="chat-section">
                <h3>💬 실시간 토론</h3>
                <div class="chat-container">
                    <div id="chat-messages" class="chat-messages"></div>
                    <div class="chat-input">
                        <input type="text" id="chat-message-input" placeholder="메시지를 입력하세요..." 
                               onkeypress="if(event.key==='Enter') sendChatMessage()">
                        <button onclick="sendChatMessage()" class="send-btn">전송</button>
                    </div>
                </div>
            </div>
        </div>
    `;
    
    // 차트 생성
    createChart(poll);
    
    // 채팅 초기화
    loadChatMessages(poll.id);
    joinChatRoom(poll.id);
    
    // WebSocket 구독
    if (stompClient && stompClient.connected) {
        subscribeToChat(poll.id);
        subscribeToVoteUpdates(poll.id);
    }
    
    // 사용자 투표 상태 확인
    checkUserVoteStatus(poll.id);
    
    // 카운트다운 타이머 시작
    if (poll.endsAt) {
        startCountdownTimer(poll.endsAt);
    }
}

// 선택지 선택
function selectOption(optionId) {
    // 이전 선택 해제
    document.querySelectorAll('.option-item').forEach(item => {
        item.classList.remove('selected');
    });
    
    // 새 선택 설정
    const selectedItem = document.querySelector(`[data-option-id="${optionId}"]`);
    if (selectedItem) {
        selectedItem.classList.add('selected');
        selectedOption = optionId;
        document.getElementById('vote-btn').disabled = false;
    }
}

// 투표 제출
async function submitVote() {
    if (!selectedOption || !currentPoll) {
        alert('선택지를 선택해주세요.');
        return;
    }
    
    try {
        if (!currentUserId) {
            currentUserId = `user_${Math.random().toString(36).substr(2, 9)}`;
        }
        
        const response = await fetch(`${API_BASE}/polls/${currentPoll.id}/vote`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                optionId: selectedOption,
                userId: currentUserId
            })
        });
        
        const result = await response.json();
        
        if (!response.ok || result.status === 'error') {
            throw new Error(result.message || '투표 제출에 실패했습니다.');
        }
        
        // 투표 버튼 비활성화
        const voteBtn = document.getElementById('vote-btn');
        voteBtn.disabled = true;
        voteBtn.textContent = '투표 완료!';
        
        // 선택지 비활성화
        document.querySelectorAll('.option-item').forEach(item => {
            item.style.pointerEvents = 'none';
            item.style.opacity = '0.7';
        });
        
        // 성공 메시지 표시
        showMessage(result.message, 'success');
        
        // 즉시 결과 업데이트
        setTimeout(() => {
            refreshPollData();
        }, 1000);
        
    } catch (error) {
        console.error('Error submitting vote:', error);
        showMessage(error.message, 'error');
    }
}

// 사용자 투표 상태 확인
async function checkUserVoteStatus(pollId) {
    if (!currentUserId) return;
    
    try {
        const response = await fetch(`${API_BASE}/polls/${pollId}/status?userId=${currentUserId}`);
        
        if (response.ok) {
            const status = await response.json();
            
            if (status.hasVoted) {
                // 이미 투표한 경우
                const voteBtn = document.getElementById('vote-btn');
                if (voteBtn) {
                    voteBtn.disabled = true;
                    voteBtn.textContent = '이미 투표하셨습니다';
                }
                
                // 투표한 선택지 표시
                if (status.userVote) {
                    const votedOption = document.querySelector(`[data-option-id="${status.userVote}"]`);
                    if (votedOption) {
                        votedOption.classList.add('selected');
                        votedOption.style.borderColor = '#e74c3c';
                        votedOption.style.backgroundColor = '#fdf2f2';
                    }
                }
                
                // 모든 선택지 비활성화
                document.querySelectorAll('.option-item').forEach(item => {
                    item.style.pointerEvents = 'none';
                    item.style.opacity = '0.7';
                });
                
                showMessage('이미 이 투표에 참여하셨습니다.', 'error');
            }
            
            // 활성 사용자 수 표시
            updateActiveUserCount(status.activeUsers);
        }
    } catch (error) {
        console.error('사용자 상태 확인 실패:', error);
    }
}

// 활성 사용자 수 업데이트
function updateActiveUserCount(count) {
    const statusElement = document.querySelector('.poll-stats');
    if (statusElement) {
        const currentText = statusElement.textContent;
        if (!currentText.includes('명 참여중')) {
            statusElement.textContent += ` | ${count}명 참여중`;
        }
    }
}

// 투표 데이터 새로고침
async function refreshPollData() {
    if (!currentPoll) return;
    
    try {
        const response = await fetch(`${API_BASE}/polls/${currentPoll.id}`);
        if (response.ok) {
            currentPoll = await response.json();
            updatePollResults();
            updateChart();
        }
    } catch (error) {
        console.error('Error refreshing poll data:', error);
    }
}

// 투표 결과 업데이트
function updatePollResults() {
    const totalVotes = currentPoll.options.reduce((sum, opt) => sum + opt.voteCount, 0);
    
    // 총 투표수 업데이트
    document.querySelector('.poll-stats').textContent = `총 ${totalVotes}표 참여`;
    
    // 각 선택지 업데이트
    currentPoll.options.forEach(option => {
        const percentage = totalVotes > 0 ? Math.round((option.voteCount / totalVotes) * 100) : 0;
        const optionItem = document.querySelector(`[data-option-id="${option.id}"]`);
        
        if (optionItem) {
            const progressBar = optionItem.querySelector('.option-progress');
            const stats = optionItem.querySelector('.option-stats');
            
            progressBar.style.width = `${percentage}%`;
            stats.innerHTML = `<span>${percentage}%</span><span>${option.voteCount}표</span>`;
        }
    });
}

// 차트 생성
function createChart(poll) {
    const ctx = document.getElementById('poll-chart');
    if (!ctx) return;
    
    // 기존 차트 삭제
    if (pollChart) {
        pollChart.destroy();
    }
    
    const totalVotes = poll.options.reduce((sum, opt) => sum + opt.voteCount, 0);
    
    pollChart = new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: poll.options.map(opt => opt.text),
            datasets: [{
                data: poll.options.map(opt => opt.voteCount),
                backgroundColor: [
                    '#3498db', '#e74c3c', '#2ecc71', '#f39c12',
                    '#9b59b6', '#1abc9c', '#e67e22', '#34495e'
                ],
                borderWidth: 2,
                borderColor: '#ffffff'
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: {
                    position: 'bottom',
                    labels: {
                        padding: 20,
                        font: {
                            size: 14
                        }
                    }
                },
                tooltip: {
                    callbacks: {
                        label: function(context) {
                            const percentage = totalVotes > 0 ? 
                                Math.round((context.raw / totalVotes) * 100) : 0;
                            return `${context.label}: ${context.raw}표 (${percentage}%)`;
                        }
                    }
                }
            }
        }
    });
}

// 차트 업데이트
function updateChart() {
    if (!pollChart || !currentPoll) return;
    
    pollChart.data.datasets[0].data = currentPoll.options.map(opt => opt.voteCount);
    pollChart.update('active');
}

// 실시간 폴링 시작
function startPolling(pollId) {
    // 기존 폴링 중지
    if (updateInterval) {
        clearInterval(updateInterval);
    }
    
    // 5초마다 업데이트
    updateInterval = setInterval(() => {
        refreshPollData();
    }, 5000);
}

// 투표 생성 처리
async function handleCreatePoll(event) {
    event.preventDefault();
    
    const title = document.getElementById('poll-title').value.trim();
    const description = document.getElementById('poll-description').value.trim();
    const endsAt = document.getElementById('poll-ends-at').value;
    const optionInputs = document.querySelectorAll('.option-input');
    
    const options = Array.from(optionInputs)
        .map(input => input.value.trim())
        .filter(option => option.length > 0);
    
    if (options.length < 2) {
        showMessage('최소 2개의 선택지를 입력해주세요.', 'error');
        return;
    }
    
    // 종료 시간 검증
    if (endsAt) {
        const endDateTime = new Date(endsAt);
        const now = new Date();
        
        if (endDateTime <= now) {
            showMessage('종료 시간은 현재 시간보다 이후여야 합니다.', 'error');
            return;
        }
    }
    
    try {
        const requestBody = {
            title: title,
            description: description,
            options: options
        };
        
        // 종료 시간이 설정된 경우에만 포함
        if (endsAt) {
            requestBody.endsAt = new Date(endsAt).toISOString().slice(0, -1); // ISO format without Z
        }
        
        // 업로드된 이미지 URL 포함
        if (uploadedImageUrl) {
            requestBody.imageUrl = uploadedImageUrl;
        }
        
        const response = await fetch(`${API_BASE}/polls`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(requestBody)
        });
        
        if (!response.ok) {
            throw new Error('투표 생성에 실패했습니다.');
        }
        
        const newPoll = await response.json();
        showMessage('투표가 성공적으로 생성되었습니다!', 'success');
        
        // 폼 초기화
        document.getElementById('create-poll-form').reset();
        resetOptions();
        removeImage();
        
        // 목록으로 돌아가기
        setTimeout(() => {
            showPollList();
            loadPolls();
        }, 1000);
        
    } catch (error) {
        console.error('Error creating poll:', error);
        showMessage(`투표 생성 실패: ${error.message}`, 'error');
    }
}

// 선택지 추가
function addOption() {
    const container = document.getElementById('options-container');
    const optionCount = container.querySelectorAll('.option-input').length;
    
    if (optionCount >= 8) {
        showMessage('최대 8개의 선택지까지 추가할 수 있습니다.', 'error');
        return;
    }
    
    const input = document.createElement('input');
    input.type = 'text';
    input.className = 'option-input';
    input.placeholder = `선택지 ${optionCount + 1}`;
    input.required = optionCount < 2;
    
    container.appendChild(input);
}

// 선택지 초기화
function resetOptions() {
    const container = document.getElementById('options-container');
    container.innerHTML = `
        <input type="text" class="option-input" placeholder="선택지 1" required>
        <input type="text" class="option-input" placeholder="선택지 2" required>
    `;
}

// 섹션 표시
function showSection(sectionId) {
    // 모든 섹션 숨기기
    document.querySelectorAll('.section').forEach(section => {
        section.classList.add('hidden');
    });
    
    // 선택된 섹션 표시
    document.getElementById(sectionId).classList.remove('hidden');
    
    // 폴링 중지
    if (updateInterval) {
        clearInterval(updateInterval);
        updateInterval = null;
    }
}

// 투표 목록 표시
function showPollList() {
    showSection('poll-list-section');
    updateNavigation('list-btn');
    loadPolls();
}

// 투표 생성 화면 표시
function showCreatePoll() {
    showSection('create-poll-section');
    updateNavigation('create-btn');
    resetOptions();
}

// 관리자 대시보드 표시
function showAdminDashboard() {
    showSection('admin-dashboard-section');
    updateNavigation('admin-btn');
    loadDashboardData();
}

// 네비게이션 업데이트
function updateNavigation(activeId) {
    document.querySelectorAll('.nav-btn').forEach(btn => {
        btn.classList.remove('active');
    });
    document.getElementById(activeId).classList.add('active');
}

// 로딩 표시
function showLoading(containerId) {
    document.getElementById(containerId).innerHTML = `
        <div class="loading">
            <p>로딩 중...</p>
        </div>
    `;
}

// 메시지 표시
function showMessage(message, type) {
    const existingMessage = document.querySelector('.message');
    if (existingMessage) {
        existingMessage.remove();
    }
    
    const messageDiv = document.createElement('div');
    messageDiv.className = `message ${type}`;
    messageDiv.textContent = message;
    
    document.querySelector('main').insertBefore(messageDiv, document.querySelector('main').firstChild);
    
    setTimeout(() => {
        messageDiv.remove();
    }, 3000);
}

// WebSocket 연결
function connectWebSocket() {
    const socket = new SockJS('/ws');
    stompClient = new StompJs.Client({
        webSocketFactory: () => socket,
        debug: (str) => console.log('STOMP: ' + str),
        onConnect: onWebSocketConnected,
        onDisconnect: onWebSocketDisconnected,
        onStompError: (frame) => {
            console.error('WebSocket STOMP Error: ', frame);
        }
    });
    
    stompClient.activate();
}

function onWebSocketConnected() {
    console.log('WebSocket 연결됨');
    
    // 현재 투표의 채팅 구독
    if (currentPoll) {
        subscribeToChat(currentPoll.id);
        subscribeToVoteUpdates(currentPoll.id);
    }
}

function onWebSocketDisconnected() {
    console.log('WebSocket 연결 해제됨');
}

function subscribeToChat(pollId) {
    if (stompClient && stompClient.connected) {
        stompClient.subscribe(`/topic/chat/${pollId}`, (message) => {
            const chatMessage = JSON.parse(message.body);
            displayChatMessage(chatMessage);
        });
    }
}

function subscribeToVoteUpdates(pollId) {
    if (stompClient && stompClient.connected) {
        stompClient.subscribe(`/topic/vote-results/${pollId}`, (message) => {
            const voteUpdate = JSON.parse(message.body);
            handleVoteUpdate(voteUpdate);
        });
    }
}

function sendChatMessage() {
    const messageInput = document.getElementById('chat-message-input');
    const message = messageInput.value.trim();
    
    if (!message || !currentPoll || !currentUserId) {
        return;
    }
    
    if (stompClient && stompClient.connected) {
        stompClient.publish({
            destination: `/app/chat/${currentPoll.id}`,
            body: JSON.stringify({
                userId: currentUserId,
                username: currentUsername,
                message: message
            })
        });
    }
    
    messageInput.value = '';
}

let hasJoinedChat = false;

function joinChatRoom(pollId) {
    if (!currentUserId) {
        currentUserId = `user_${Math.random().toString(36).substr(2, 9)}`;
        currentUsername = `사용자${Math.floor(Math.random() * 1000)}`;
    }
    
    // 이미 채팅방에 입장했다면 중복 입장하지 않음
    if (hasJoinedChat) {
        return;
    }
    
    if (stompClient && stompClient.connected) {
        stompClient.publish({
            destination: `/app/chat/join/${pollId}`,
            body: JSON.stringify({
                userId: currentUserId,
                username: currentUsername
            })
        });
        hasJoinedChat = true;
    }
}

async function loadChatMessages(pollId) {
    try {
        const response = await fetch(`/api/chat/${pollId}/messages`);
        if (response.ok) {
            const messages = await response.json();
            const chatContainer = document.getElementById('chat-messages');
            chatContainer.innerHTML = '';
            
            messages.forEach(message => {
                displayChatMessage(message);
            });
            
            scrollChatToBottom();
        }
    } catch (error) {
        console.error('채팅 메시지 로드 실패:', error);
    }
}

function displayChatMessage(message) {
    const chatContainer = document.getElementById('chat-messages');
    const messageDiv = document.createElement('div');
    
    let messageClass = 'chat-message';
    if (message.messageType === 'SYSTEM' || message.messageType === 'USER_JOIN') {
        messageClass += ' system-message';
    } else if (message.userId === currentUserId) {
        messageClass += ' my-message';
    }
    
    const timestamp = new Date(message.timestamp).toLocaleTimeString('ko-KR', {
        hour: '2-digit',
        minute: '2-digit'
    });
    
    messageDiv.className = messageClass;
    messageDiv.innerHTML = `
        <div class="message-header">
            <span class="username">${message.username}</span>
            <span class="timestamp">${timestamp}</span>
        </div>
        <div class="message-content">${message.message}</div>
    `;
    
    chatContainer.appendChild(messageDiv);
    scrollChatToBottom();
}

function scrollChatToBottom() {
    const chatContainer = document.getElementById('chat-messages');
    chatContainer.scrollTop = chatContainer.scrollHeight;
}

function handleVoteUpdate(voteUpdate) {
    // 실시간 투표 결과 업데이트
    if (currentPoll && voteUpdate.pollId === currentPoll.id) {
        // WebSocket으로 받은 데이터로 즉시 업데이트
        currentPoll = voteUpdate.poll;
        updatePollResults();
        updateChart();
        
        console.log('실시간 투표 결과 업데이트됨:', voteUpdate);
    }
}

// 카운트다운 타이머 시작
function startCountdownTimer(endsAt) {
    // 기존 타이머 정리
    if (countdownInterval) {
        clearInterval(countdownInterval);
    }
    
    const endTime = new Date(endsAt).getTime();
    const timerElement = document.getElementById('poll-timer');
    
    if (!timerElement) return;
    
    countdownInterval = setInterval(() => {
        const now = new Date().getTime();
        const distance = endTime - now;
        
        if (distance < 0) {
            // 시간 종료
            clearInterval(countdownInterval);
            timerElement.innerHTML = `
                <div class="timer-expired">
                    <span class="timer-icon">⏰</span>
                    <span class="timer-text">투표가 종료되었습니다</span>
                </div>
            `;
            
            // 투표 버튼 비활성화
            const voteBtn = document.getElementById('vote-btn');
            if (voteBtn) {
                voteBtn.disabled = true;
                voteBtn.textContent = '투표 종료됨';
            }
            
            // 선택지 비활성화
            document.querySelectorAll('.option-item').forEach(item => {
                item.style.pointerEvents = 'none';
                item.style.opacity = '0.7';
            });
            
            return;
        }
        
        // 시간 계산
        const days = Math.floor(distance / (1000 * 60 * 60 * 24));
        const hours = Math.floor((distance % (1000 * 60 * 60 * 24)) / (1000 * 60 * 60));
        const minutes = Math.floor((distance % (1000 * 60 * 60)) / (1000 * 60));
        const seconds = Math.floor((distance % (1000 * 60)) / 1000);
        
        // 시간에 따른 스타일 변경
        let timerClass = 'timer-normal';
        if (distance < 5 * 60 * 1000) { // 5분 미만
            timerClass = 'timer-critical';
        } else if (distance < 30 * 60 * 1000) { // 30분 미만
            timerClass = 'timer-warning';
        }
        
        // 표시할 텍스트 결정
        let displayText = '';
        if (days > 0) {
            displayText = `${days}일 ${hours}시간 ${minutes}분`;
        } else if (hours > 0) {
            displayText = `${hours}시간 ${minutes}분 ${seconds}초`;
        } else if (minutes > 0) {
            displayText = `${minutes}분 ${seconds}초`;
        } else {
            displayText = `${seconds}초`;
        }
        
        timerElement.innerHTML = `
            <div class="timer-container ${timerClass}">
                <span class="timer-icon">⏰</span>
                <span class="timer-label">남은 시간:</span>
                <span class="timer-value">${displayText}</span>
            </div>
        `;
    }, 1000);
}

// 페이지 언로드 시 정리
window.addEventListener('beforeunload', function() {
    if (updateInterval) {
        clearInterval(updateInterval);
    }
    if (countdownInterval) {
        clearInterval(countdownInterval);
    }
    if (pollChart) {
        pollChart.destroy();
    }
    if (stompClient) {
        stompClient.deactivate();
    }
});

// 관리자 대시보드 데이터 로드
async function loadDashboardData() {
    try {
        showLoading('admin-dashboard-section');
        
        const response = await fetch('/api/admin/dashboard');
        if (!response.ok) {
            throw new Error('대시보드 데이터를 불러오는데 실패했습니다.');
        }
        
        const data = await response.json();
        displayDashboardData(data);
        
        // 시스템 상태도 로드
        loadSystemHealth();
        
    } catch (error) {
        console.error('대시보드 데이터 로드 실패:', error);
        document.getElementById('admin-dashboard-section').innerHTML = 
            `<div class="error">대시보드 데이터를 불러오는데 실패했습니다: ${error.message}</div>`;
    }
}

// 대시보드 데이터 표시
function displayDashboardData(data) {
    // 전체 통계 업데이트
    document.getElementById('total-polls').textContent = data.totalPolls || 0;
    document.getElementById('total-votes').textContent = data.totalVotes || 0;
    document.getElementById('total-users').textContent = data.totalActiveUsers || 0;
    document.getElementById('total-chats').textContent = data.totalChatMessages || 0;
    
    // 투표 테이블 업데이트
    const tableBody = document.querySelector('#polls-table tbody');
    tableBody.innerHTML = '';
    
    if (data.polls && data.polls.length > 0) {
        data.polls.forEach(poll => {
            const row = document.createElement('tr');
            
            const createdAt = new Date(poll.createdAt).toLocaleDateString('ko-KR', {
                year: '2-digit',
                month: '2-digit',
                day: '2-digit',
                hour: '2-digit',
                minute: '2-digit'
            });
            
            row.innerHTML = `
                <td>${poll.id}</td>
                <td title="${poll.description || ''}">${poll.title}</td>
                <td>${createdAt}</td>
                <td>${poll.totalVotes}</td>
                <td>${poll.activeUsers}</td>
                <td>${poll.chatMessages}</td>
                <td>
                    <span class="status-badge ${poll.active ? 'active' : 'inactive'}">
                        ${poll.active ? '활성' : '비활성'}
                    </span>
                </td>
                <td>
                    <button class="admin-action-btn view" onclick="showPollDetail(${poll.id})">보기</button>
                    <button class="admin-action-btn toggle" onclick="togglePoll(${poll.id})">
                        ${poll.active ? '비활성화' : '활성화'}
                    </button>
                </td>
            `;
            
            tableBody.appendChild(row);
        });
    } else {
        tableBody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #7f8c8d;">등록된 투표가 없습니다.</td></tr>';
    }
}

// 시스템 상태 로드
async function loadSystemHealth() {
    try {
        const response = await fetch('/api/admin/system/health');
        if (response.ok) {
            const health = await response.json();
            displaySystemHealth(health);
        }
    } catch (error) {
        console.error('시스템 상태 로드 실패:', error);
    }
}

// 시스템 상태 표시
function displaySystemHealth(health) {
    const container = document.getElementById('system-health');
    
    const uptime = Math.floor(health.uptime / 1000 / 60); // 분 단위
    const memoryUsed = Math.round((health.memory.used / 1024 / 1024)) + ' MB';
    const memoryTotal = Math.round((health.memory.total / 1024 / 1024)) + ' MB';
    
    container.innerHTML = `
        <div class="health-item">
            <span class="health-label">시스템 상태</span>
            <span class="health-status ${health.status.toLowerCase()}">
                ${health.status}
            </span>
        </div>
        <div class="health-item">
            <span class="health-label">가동 시간</span>
            <span class="health-value">${uptime}분</span>
        </div>
        <div class="health-item">
            <span class="health-label">메모리 사용량</span>
            <span class="health-value">${memoryUsed} / ${memoryTotal}</span>
        </div>
        <div class="health-item">
            <span class="health-label">마지막 업데이트</span>
            <span class="health-value">${new Date(health.timestamp).toLocaleTimeString('ko-KR')}</span>
        </div>
    `;
}

// 투표 상태 토글
async function togglePoll(pollId) {
    try {
        const response = await fetch(`/api/admin/polls/${pollId}/toggle`, {
            method: 'POST'
        });
        
        if (response.ok) {
            const result = await response.json();
            showMessage(result.message, 'success');
            
            // 대시보드 새로고침
            setTimeout(() => {
                loadDashboardData();
            }, 1000);
        } else {
            throw new Error('투표 상태 변경에 실패했습니다.');
        }
    } catch (error) {
        console.error('투표 상태 변경 실패:', error);
        showMessage(error.message, 'error');
    }
}

// 사용자 초기화
async function initializeUser() {
    // 사용자 ID가 없으면 생성
    if (!currentUserId) {
        currentUserId = localStorage.getItem('userId');
        if (!currentUserId) {
            currentUserId = `user_${Math.random().toString(36).substr(2, 9)}`;
            localStorage.setItem('userId', currentUserId);
        }
    }
    
    try {
        // 사용자 등록/업데이트
        const response = await fetch('/api/users/register', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                userId: currentUserId,
                nickname: currentUsername
            })
        });
        
        if (response.ok) {
            currentUser = await response.json();
            currentUsername = currentUser.nickname;
            updateUserDisplay();
        }
        
        // 기본 아바타 목록 로드
        await loadAvailableAvatars();
        
    } catch (error) {
        console.error('사용자 초기화 실패:', error);
    }
}

// 사용자 표시 업데이트
function updateUserDisplay() {
    if (currentUser) {
        document.getElementById('user-avatar').textContent = currentUser.avatarUrl || '👤';
        document.getElementById('user-nickname').textContent = currentUser.nickname || '게스트';
    }
}

// 사용자 설정 화면 표시
function showUserSettings() {
    showSection('user-settings-section');
    updateNavigation('');
    loadUserSettings();
}

// 사용자 설정 로드
async function loadUserSettings() {
    try {
        // 현재 사용자 정보 로드
        if (currentUser) {
            document.getElementById('nickname-input').value = currentUser.nickname || '';
            
            // 사용자 정보 표시
            if (currentUser.createdAt) {
                document.getElementById('user-created-at').textContent = 
                    new Date(currentUser.createdAt).toLocaleDateString('ko-KR');
            }
            
            if (currentUser.lastActive) {
                document.getElementById('user-last-active').textContent = 
                    new Date(currentUser.lastActive).toLocaleString('ko-KR');
            }
            
            // 아바타 그리드 표시
            displayAvatarGrid();
        }
    } catch (error) {
        console.error('사용자 설정 로드 실패:', error);
    }
}

// 사용 가능한 아바타 로드
async function loadAvailableAvatars() {
    try {
        const response = await fetch('/api/users/avatars/default');
        if (response.ok) {
            availableAvatars = await response.json();
        }
    } catch (error) {
        console.error('아바타 목록 로드 실패:', error);
    }
}

// 아바타 그리드 표시
function displayAvatarGrid() {
    const grid = document.getElementById('avatar-grid');
    if (!grid || availableAvatars.length === 0) return;
    
    grid.innerHTML = availableAvatars.map(avatar => `
        <div class="avatar-option ${currentUser && currentUser.avatarUrl === avatar ? 'selected' : ''}" 
             onclick="selectAvatar('${avatar}')">
            ${avatar}
        </div>
    `).join('');
}

// 아바타 선택
async function selectAvatar(avatarUrl) {
    try {
        const response = await fetch(`/api/users/${currentUserId}/avatar`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                avatarUrl: avatarUrl,
                avatarType: 'DEFAULT'
            })
        });
        
        const result = await response.json();
        
        if (result.success) {
            currentUser = result.user;
            updateUserDisplay();
            displayAvatarGrid();
            showFeedback('avatar-feedback', result.message, 'success');
        } else {
            showFeedback('avatar-feedback', result.message, 'error');
        }
    } catch (error) {
        console.error('아바타 변경 실패:', error);
        showFeedback('avatar-feedback', '아바타 변경에 실패했습니다.', 'error');
    }
}

// 닉네임 업데이트
async function updateNickname() {
    const nicknameInput = document.getElementById('nickname-input');
    const newNickname = nicknameInput.value.trim();
    
    if (!newNickname) {
        showFeedback('nickname-feedback', '닉네임을 입력해주세요.', 'error');
        return;
    }
    
    if (newNickname === currentUser.nickname) {
        showFeedback('nickname-feedback', '현재 닉네임과 동일합니다.', 'error');
        return;
    }
    
    try {
        const response = await fetch(`/api/users/${currentUserId}/nickname`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                nickname: newNickname
            })
        });
        
        const result = await response.json();
        
        if (result.success) {
            currentUser = result.user;
            currentUsername = currentUser.nickname;
            updateUserDisplay();
            showFeedback('nickname-feedback', result.message, 'success');
        } else {
            showFeedback('nickname-feedback', result.message, 'error');
        }
    } catch (error) {
        console.error('닉네임 변경 실패:', error);
        showFeedback('nickname-feedback', '닉네임 변경에 실패했습니다.', 'error');
    }
}

// 피드백 메시지 표시
function showFeedback(elementId, message, type) {
    const element = document.getElementById(elementId);
    if (!element) return;
    
    element.textContent = message;
    element.className = `feedback-message ${type}`;
    
    setTimeout(() => {
        element.className = 'feedback-message';
        element.textContent = '';
    }, 3000);
}

// PDF로 내보내기
async function exportToPdf(pollId) {
    try {
        showMessage('PDF 생성 중...', 'info');
        
        const response = await fetch(`/api/export/polls/${pollId}/pdf`);
        
        if (!response.ok) {
            throw new Error('PDF 생성에 실패했습니다.');
        }
        
        const blob = await response.blob();
        const url = window.URL.createObjectURL(blob);
        
        const a = document.createElement('a');
        a.href = url;
        a.download = `투표결과_${pollId}_${getCurrentTimestamp()}.pdf`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
        
        showMessage('PDF 다운로드가 시작되었습니다!', 'success');
        
    } catch (error) {
        console.error('PDF 내보내기 실패:', error);
        showMessage(`PDF 생성 실패: ${error.message}`, 'error');
    }
}

// Excel로 내보내기
async function exportToExcel(pollId) {
    try {
        showMessage('Excel 생성 중...', 'info');
        
        const response = await fetch(`/api/export/polls/${pollId}/excel`);
        
        if (!response.ok) {
            throw new Error('Excel 생성에 실패했습니다.');
        }
        
        const blob = await response.blob();
        const url = window.URL.createObjectURL(blob);
        
        const a = document.createElement('a');
        a.href = url;
        a.download = `투표결과_${pollId}_${getCurrentTimestamp()}.xlsx`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
        
        showMessage('Excel 다운로드가 시작되었습니다!', 'success');
        
    } catch (error) {
        console.error('Excel 내보내기 실패:', error);
        showMessage(`Excel 생성 실패: ${error.message}`, 'error');
    }
}

// 차트 이미지로 저장
function exportChartImage() {
    try {
        const canvas = document.getElementById('poll-chart');
        if (!canvas || !pollChart) {
            throw new Error('차트를 찾을 수 없습니다.');
        }
        
        // Canvas를 이미지로 변환
        canvas.toBlob(function(blob) {
            const url = window.URL.createObjectURL(blob);
            
            const a = document.createElement('a');
            a.href = url;
            a.download = `투표차트_${currentPoll.id}_${getCurrentTimestamp()}.png`;
            document.body.appendChild(a);
            a.click();
            document.body.removeChild(a);
            window.URL.revokeObjectURL(url);
            
            showMessage('차트 이미지 다운로드가 시작되었습니다!', 'success');
        }, 'image/png', 1.0);
        
    } catch (error) {
        console.error('차트 이미지 저장 실패:', error);
        showMessage(`이미지 저장 실패: ${error.message}`, 'error');
    }
}

// 현재 타임스탬프 생성
function getCurrentTimestamp() {
    const now = new Date();
    return now.getFullYear() + 
        String(now.getMonth() + 1).padStart(2, '0') +
        String(now.getDate()).padStart(2, '0') + '_' +
        String(now.getHours()).padStart(2, '0') +
        String(now.getMinutes()).padStart(2, '0') +
        String(now.getSeconds()).padStart(2, '0');
}

// 중복 제거됨 - 위에서 이미 connectWebSocket() 호출됨

// 이미지 업로드 관련 함수들

// 이미지 파일 선택 트리거
function triggerImageUpload() {
    document.getElementById('poll-image').click();
}

// 이미지 파일 선택 처리
async function handleImageSelect(event) {
    const file = event.target.files[0];
    if (!file) return;
    
    // 파일 크기 검증 (5MB)
    if (file.size > 5 * 1024 * 1024) {
        showMessage('파일 크기가 너무 큽니다. 최대 5MB까지 업로드 가능합니다.', 'error');
        return;
    }
    
    // 파일 형식 검증
    if (!file.type.startsWith('image/')) {
        showMessage('이미지 파일만 업로드 가능합니다.', 'error');
        return;
    }
    
    // 지원 형식 확인
    const supportedTypes = ['image/jpeg', 'image/jpg', 'image/png', 'image/gif', 'image/webp'];
    if (!supportedTypes.includes(file.type)) {
        showMessage('JPG, PNG, GIF, WebP 형식의 이미지만 지원합니다.', 'error');
        return;
    }
    
    try {
        // 미리보기 표시
        showImagePreview(file);
        
        // 업로드 진행 표시
        showUploadProgress();
        
        // 서버에 업로드
        await uploadImage(file);
        
    } catch (error) {
        console.error('Image upload error:', error);
        showMessage(`이미지 업로드 실패: ${error.message}`, 'error');
        hideUploadProgress();
    }
}

// 이미지 미리보기 표시
function showImagePreview(file) {
    const reader = new FileReader();
    reader.onload = function(e) {
        const previewImg = document.getElementById('preview-img');
        const previewContainer = document.getElementById('image-preview');
        
        previewImg.src = e.target.result;
        previewContainer.classList.remove('hidden');
    };
    reader.readAsDataURL(file);
}

// 업로드 진행률 표시
function showUploadProgress() {
    const progressContainer = document.getElementById('upload-progress');
    const progressFill = progressContainer.querySelector('.progress-fill');
    
    progressContainer.classList.remove('hidden');
    progressFill.style.width = '0%';
    
    // 가상 진행률 애니메이션
    let progress = 0;
    const interval = setInterval(() => {
        progress += Math.random() * 30;
        if (progress > 90) progress = 90;
        progressFill.style.width = progress + '%';
    }, 200);
    
    // 인터벌 참조 저장
    progressContainer.progressInterval = interval;
}

// 업로드 진행률 숨기기
function hideUploadProgress() {
    const progressContainer = document.getElementById('upload-progress');
    const progressFill = progressContainer.querySelector('.progress-fill');
    
    if (progressContainer.progressInterval) {
        clearInterval(progressContainer.progressInterval);
    }
    
    progressFill.style.width = '100%';
    setTimeout(() => {
        progressContainer.classList.add('hidden');
        progressFill.style.width = '0%';
    }, 500);
}

// 서버에 이미지 업로드
async function uploadImage(file) {
    const formData = new FormData();
    formData.append('file', file);
    
    const response = await fetch('/api/files/upload/image', {
        method: 'POST',
        body: formData
    });
    
    const result = await response.json();
    
    if (!response.ok || !result.success) {
        throw new Error(result.message || '이미지 업로드에 실패했습니다.');
    }
    
    uploadedImageUrl = result.imageUrl;
    hideUploadProgress();
    showMessage('이미지가 업로드되었습니다!', 'success');
}

// 이미지 제거
function removeImage() {
    const previewContainer = document.getElementById('image-preview');
    const fileInput = document.getElementById('poll-image');
    
    previewContainer.classList.add('hidden');
    fileInput.value = '';
    uploadedImageUrl = null;
    
    hideUploadProgress();
}

// 알림 관련 함수들

// 알림 화면 표시
function showNotifications() {
    showSection('notification-section');
    loadNotifications();
}

// 알림 화면 숨기기
function hideNotifications() {
    showSection('poll-list-section');
}

// 알림 목록 로드
async function loadNotifications() {
    if (!currentUserId) return;
    
    try {
        const response = await fetch(`/api/notifications/${currentUserId}`);
        if (!response.ok) {
            throw new Error('알림을 불러오는데 실패했습니다.');
        }
        
        const notifications = await response.json();
        displayNotifications(notifications);
        updateNotificationBadge();
        
    } catch (error) {
        console.error('Error loading notifications:', error);
        document.getElementById('notification-container').innerHTML = 
            '<div class="error">알림을 불러오는데 실패했습니다.</div>';
    }
}

// 알림 표시
function displayNotifications(notifications) {
    const container = document.getElementById('notification-container');
    
    if (notifications.length === 0) {
        container.innerHTML = '<div class="loading">알림이 없습니다.</div>';
        return;
    }
    
    container.innerHTML = notifications.map(notification => {
        const isUnread = notification.status === 'UNREAD';
        const typeClass = notification.type.toLowerCase().replace('_', '-');
        const createdAt = new Date(notification.createdAt);
        const timeAgo = formatTimeAgo(createdAt);
        
        return `
            <div class="notification-item ${isUnread ? 'unread' : ''}" onclick="markNotificationAsRead(${notification.id})">
                <div class="notification-type ${typeClass}">
                    ${formatNotificationType(notification.type)}
                </div>
                <div class="notification-title">${notification.title}</div>
                <div class="notification-message">${notification.message}</div>
                <div class="notification-time">${timeAgo}</div>
            </div>
        `;
    }).join('');
}

// 알림 타입 포맷
function formatNotificationType(type) {
    const typeMap = {
        'VOTE_CREATED': '새 투표',
        'VOTE_ENDED': '투표 종료',
        'VOTE_RESULT': '투표 결과',
        'POLL_REMINDER': '참여 알림',
        'SYSTEM_ANNOUNCEMENT': '시스템 공지'
    };
    return typeMap[type] || type;
}

// 시간 경과 포맷
function formatTimeAgo(date) {
    const now = new Date();
    const diff = now - date;
    const seconds = Math.floor(diff / 1000);
    const minutes = Math.floor(seconds / 60);
    const hours = Math.floor(minutes / 60);
    const days = Math.floor(hours / 24);
    
    if (days > 0) {
        return `${days}일 전`;
    } else if (hours > 0) {
        return `${hours}시간 전`;
    } else if (minutes > 0) {
        return `${minutes}분 전`;
    } else {
        return '방금 전';
    }
}

// 알림 읽음 처리
async function markNotificationAsRead(notificationId) {
    try {
        const response = await fetch(`/api/notifications/${notificationId}/read`, {
            method: 'POST'
        });
        
        if (response.ok) {
            loadNotifications(); // 알림 목록 새로고침
        }
    } catch (error) {
        console.error('알림 읽음 처리 실패:', error);
    }
}

// 모든 알림 읽음 처리
async function markAllNotificationsAsRead() {
    if (!currentUserId) return;
    
    try {
        const response = await fetch(`/api/notifications/${currentUserId}/read-all`, {
            method: 'POST'
        });
        
        if (response.ok) {
            loadNotifications(); // 알림 목록 새로고침
            showMessage('모든 알림이 읽음으로 표시되었습니다.', 'success');
        }
    } catch (error) {
        console.error('모든 알림 읽음 처리 실패:', error);
        showMessage('알림 처리 중 오류가 발생했습니다.', 'error');
    }
}

// 알림 배지 업데이트
async function updateNotificationBadge() {
    if (!currentUserId) return;
    
    try {
        const response = await fetch(`/api/notifications/${currentUserId}/count`);
        if (response.ok) {
            const data = await response.json();
            const badge = document.getElementById('notification-badge');
            const count = data.unreadCount;
            
            if (count > 0) {
                badge.textContent = count > 99 ? '99+' : count;
                badge.classList.remove('hidden');
            } else {
                badge.classList.add('hidden');
            }
        }
    } catch (error) {
        console.error('알림 배지 업데이트 실패:', error);
    }
}

// 주기적으로 알림 배지 업데이트
setInterval(updateNotificationBadge, 30000); // 30초마다 체크

// PWA 관련 기능들

let deferredPrompt = null;

// PWA 설치 프롬프트 이벤트 처리
window.addEventListener('beforeinstallprompt', (e) => {
    console.log('PWA: Install prompt available');
    e.preventDefault();
    deferredPrompt = e;
    showInstallBanner();
});

// 앱 설치 완료 이벤트
window.addEventListener('appinstalled', () => {
    console.log('PWA: App installed successfully');
    hideInstallBanner();
    showMessage('앱이 성공적으로 설치되었습니다!', 'success');
    deferredPrompt = null;
});

// Service Worker 등록
async function registerServiceWorker() {
    if ('serviceWorker' in navigator) {
        try {
            const registration = await navigator.serviceWorker.register('/sw.js', {
                scope: '/'
            });
            
            console.log('Service Worker: Registered successfully', registration);
            
            // Service Worker 업데이트 확인
            registration.addEventListener('updatefound', () => {
                console.log('Service Worker: New version available');
                const newWorker = registration.installing;
                
                newWorker.addEventListener('statechange', () => {
                    if (newWorker.state === 'installed' && navigator.serviceWorker.controller) {
                        console.log('Service Worker: New version ready');
                        showUpdateAvailable();
                    }
                });
            });
            
            return registration;
        } catch (error) {
            console.error('Service Worker: Registration failed', error);
        }
    }
}

// PWA 설치 배너 표시
function showInstallBanner() {
    const banner = document.getElementById('pwa-install-banner');
    if (!banner) {
        createInstallBanner();
    } else {
        banner.classList.add('show');
    }
}

// PWA 설치 배너 생성
function createInstallBanner() {
    const banner = document.createElement('div');
    banner.id = 'pwa-install-banner';
    banner.className = 'pwa-install-banner show';
    banner.innerHTML = `
        <div>
            📱 투표앱을 홈화면에 설치하여 더 편리하게 이용하세요!
            <button onclick="installPWA()" class="pwa-install-btn">설치하기</button>
            <button onclick="hideInstallBanner()" class="pwa-close-btn">나중에</button>
        </div>
    `;
    document.body.appendChild(banner);
}

// PWA 설치 배너 숨기기
function hideInstallBanner() {
    const banner = document.getElementById('pwa-install-banner');
    if (banner) {
        banner.classList.remove('show');
        setTimeout(() => {
            banner.remove();
        }, 300);
    }
}

// PWA 설치 실행
async function installPWA() {
    if (!deferredPrompt) {
        console.log('PWA: Install prompt not available');
        showMessage('설치가 불가능합니다. 브라우저 메뉴에서 "홈화면에 추가"를 선택해주세요.', 'info');
        return;
    }
    
    try {
        deferredPrompt.prompt();
        const { outcome } = await deferredPrompt.userChoice;
        
        console.log('PWA: User choice:', outcome);
        
        if (outcome === 'accepted') {
            showMessage('앱 설치가 시작되었습니다!', 'success');
        } else {
            showMessage('앱 설치가 취소되었습니다.', 'info');
        }
        
        deferredPrompt = null;
        hideInstallBanner();
        
    } catch (error) {
        console.error('PWA: Install failed', error);
        showMessage('설치 중 오류가 발생했습니다.', 'error');
    }
}

// Service Worker 업데이트 알림
function showUpdateAvailable() {
    if (confirm('새로운 버전이 있습니다. 업데이트를 적용하시겠습니까?')) {
        window.location.reload();
    }
}

// 오프라인 상태 확인
function checkOnlineStatus() {
    if (!navigator.onLine) {
        showMessage('오프라인 상태입니다. 일부 기능이 제한될 수 있습니다.', 'warning');
    }
}

// 네트워크 상태 모니터링
window.addEventListener('online', () => {
    showMessage('인터넷에 연결되었습니다!', 'success');
    // 오프라인 중 저장된 데이터 동기화
    syncOfflineData();
});

window.addEventListener('offline', () => {
    showMessage('오프라인 상태입니다.', 'warning');
});

// 오프라인 데이터 동기화 (추후 구현)
function syncOfflineData() {
    console.log('Syncing offline data...');
    // 오프라인 중 저장된 투표 등을 서버와 동기화
}

// 모바일 터치 제스처 지원
let touchStartX = null;
let touchStartY = null;

document.addEventListener('touchstart', (e) => {
    touchStartX = e.touches[0].clientX;
    touchStartY = e.touches[0].clientY;
});

document.addEventListener('touchend', (e) => {
    if (!touchStartX || !touchStartY) return;
    
    const touchEndX = e.changedTouches[0].clientX;
    const touchEndY = e.changedTouches[0].clientY;
    const diffX = touchStartX - touchEndX;
    const diffY = touchStartY - touchEndY;
    
    // 수평 스와이프 감지 (좌우 50px 이상, 수직 이동은 100px 이하)
    if (Math.abs(diffX) > 50 && Math.abs(diffY) < 100) {
        if (diffX > 0) {
            // 왼쪽으로 스와이프 - 다음 화면
            console.log('Swipe left detected');
        } else {
            // 오른쪽으로 스와이프 - 이전 화면
            console.log('Swipe right detected');
            const backBtn = document.querySelector('.back-btn:not(.hidden)');
            if (backBtn) {
                backBtn.click();
            }
        }
    }
    
    touchStartX = null;
    touchStartY = null;
});

// 앱 초기화 시 PWA 기능 설정
document.addEventListener('DOMContentLoaded', async () => {
    console.log('Initializing PWA features...');
    
    await registerServiceWorker();
    checkOnlineStatus();
    
    // 사용자 초기화 시 알림 배지 업데이트
    setTimeout(updateNotificationBadge, 1000);
});

// 키보드 단축키 지원
document.addEventListener('keydown', (e) => {
    // Ctrl/Cmd + 숫자 키로 섹션 전환
    if ((e.ctrlKey || e.metaKey) && e.key >= '1' && e.key <= '3') {
        e.preventDefault();
        const sectionMap = {
            '1': 'showPollList',
            '2': 'showCreatePoll', 
            '3': 'showAdminDashboard'
        };
        
        const funcName = sectionMap[e.key];
        if (funcName && window[funcName]) {
            window[funcName]();
        }
    }
    
    // ESC 키로 모달 닫기
    if (e.key === 'Escape') {
        const currentSection = document.querySelector('.section:not(.hidden)');
        if (currentSection && currentSection.id !== 'poll-list-section') {
            showPollList();
        }
    }
});

// 고급 투표 기능들

// 투표 유형 변경 처리
function handlePollTypeChange() {
    const pollType = document.getElementById('poll-type').value;
    const multipleOptions = document.getElementById('multiple-choice-options');
    
    if (pollType === 'MULTIPLE_CHOICE') {
        multipleOptions.classList.remove('hidden');
        
        // 최대 선택 개수를 선택지 개수로 자동 설정
        const optionCount = document.querySelectorAll('.option-input').length;
        document.getElementById('max-selections').value = Math.min(optionCount, 5);
    } else {
        multipleOptions.classList.add('hidden');
    }
}

// 분석 대시보드 관련 함수들

function showAnalyticsDashboard() {
    showSection('analytics-dashboard-section');
    loadPollSelectList();
    
    // 네비게이션 버튼 업데이트
    document.querySelectorAll('.nav-btn').forEach(btn => btn.classList.remove('active'));
    document.getElementById('analytics-btn').classList.add('active');
}

// 분석용 투표 목록 로드
async function loadPollSelectList() {
    try {
        const response = await fetch(`${API_BASE}/polls`);
        if (!response.ok) {
            throw new Error('투표 목록을 불러오는데 실패했습니다.');
        }
        
        const polls = await response.json();
        const select = document.getElementById('analytics-poll-select');
        
        select.innerHTML = '<option value="">투표를 선택하세요</option>';
        polls.forEach(poll => {
            const option = document.createElement('option');
            option.value = poll.id;
            option.textContent = `${poll.title} (${poll.pollType || 'SINGLE_CHOICE'})`;
            select.appendChild(option);
        });
        
    } catch (error) {
        console.error('투표 목록 로드 실패:', error);
        showMessage('투표 목록을 불러오는데 실패했습니다.', 'error');
    }
}

// 선택된 투표의 분석 로드
async function loadPollAnalytics() {
    const pollId = document.getElementById('analytics-poll-select').value;
    if (!pollId) {
        document.getElementById('analytics-content').classList.add('hidden');
        return;
    }
    
    try {
        // 참여 분석
        const participationResponse = await fetch(`/api/analytics/polls/${pollId}/participation`);
        const participationData = await participationResponse.json();
        
        // 행동 분석
        const behaviorResponse = await fetch(`/api/analytics/polls/${pollId}/behavior`);
        const behaviorData = await behaviorResponse.json();
        
        // 트렌드 분석
        const trendResponse = await fetch(`/api/analytics/polls/${pollId}/trends`);
        const trendData = await trendResponse.json();
        
        // UI 업데이트
        updateAnalyticsUI(participationData, behaviorData, trendData);
        document.getElementById('analytics-content').classList.remove('hidden');
        
    } catch (error) {
        console.error('분석 데이터 로드 실패:', error);
        showMessage('분석 데이터를 불러오는데 실패했습니다.', 'error');
    }
}

// 분석 UI 업데이트
function updateAnalyticsUI(participation, behavior, trend) {
    // 기본 통계 업데이트
    document.getElementById('unique-participants').textContent = participation.uniqueParticipants || 0;
    document.getElementById('total-votes-analytics').textContent = participation.totalVotes || 0;
    document.getElementById('avg-votes-per-user').textContent = 
        Math.round((participation.averageVotesPerUser || 0) * 100) / 100;
    document.getElementById('votes-per-minute').textContent = 
        Math.round((trend.averageVotesPerMinute || 0) * 100) / 100;
    
    // 시간대별 차트
    if (participation.hourlyParticipation) {
        createHourlyChart(participation.hourlyParticipation);
    }
    
    // 트렌드 차트
    if (trend.cumulativeTrends) {
        createTrendChart(trend);
    }
    
    // 참여 분포 차트
    if (behavior.participationDistribution) {
        createParticipationChart(behavior.participationDistribution);
    }
    
    // 상위 참여자 목록
    if (behavior.topParticipants) {
        updateTopParticipants(behavior.topParticipants);
    }
    
    // 가중치 분석 (가중치 투표인 경우)
    if (trend.weightedRatings) {
        createRatingChart(trend.weightedRatings);
        document.getElementById('weighted-analysis').classList.remove('hidden');
    } else {
        document.getElementById('weighted-analysis').classList.add('hidden');
    }
}

// 시간대별 참여 차트 생성
function createHourlyChart(data) {
    const ctx = document.getElementById('hourly-chart').getContext('2d');
    
    if (window.hourlyChart) {
        window.hourlyChart.destroy();
    }
    
    window.hourlyChart = new Chart(ctx, {
        type: 'bar',
        data: {
            labels: data.labels || [],
            datasets: [{
                label: '참여 수',
                data: data.data || [],
                backgroundColor: 'rgba(52, 152, 219, 0.8)',
                borderColor: 'rgba(52, 152, 219, 1)',
                borderWidth: 1
            }]
        },
        options: {
            responsive: true,
            scales: {
                y: {
                    beginAtZero: true
                }
            }
        }
    });
}

// 트렌드 차트 생성
function createTrendChart(data) {
    const ctx = document.getElementById('trend-chart').getContext('2d');
    
    if (window.trendChart) {
        window.trendChart.destroy();
    }
    
    const datasets = [];
    const colors = ['#e74c3c', '#3498db', '#2ecc71', '#f39c12', '#9b59b6'];
    let colorIndex = 0;
    
    Object.entries(data.cumulativeTrends || {}).forEach(([option, values]) => {
        datasets.push({
            label: option,
            data: values,
            borderColor: colors[colorIndex % colors.length],
            backgroundColor: colors[colorIndex % colors.length] + '20',
            fill: false,
            tension: 0.1
        });
        colorIndex++;
    });
    
    window.trendChart = new Chart(ctx, {
        type: 'line',
        data: {
            labels: data.timeLabels || [],
            datasets: datasets
        },
        options: {
            responsive: true,
            scales: {
                y: {
                    beginAtZero: true
                }
            }
        }
    });
}

// 참여 분포 차트 생성
function createParticipationChart(data) {
    const ctx = document.getElementById('participation-chart').getContext('2d');
    
    if (window.participationChart) {
        window.participationChart.destroy();
    }
    
    window.participationChart = new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: Object.keys(data || {}),
            datasets: [{
                data: Object.values(data || {}),
                backgroundColor: ['#3498db', '#e74c3c', '#2ecc71', '#f39c12']
            }]
        },
        options: {
            responsive: true
        }
    });
}

// 평점 차트 생성
function createRatingChart(data) {
    const ctx = document.getElementById('rating-chart').getContext('2d');
    
    if (window.ratingChart) {
        window.ratingChart.destroy();
    }
    
    const labels = Object.keys(data || {});
    const avgScores = labels.map(label => data[label].averageScore);
    const voteCounts = labels.map(label => data[label].voteCount);
    
    window.ratingChart = new Chart(ctx, {
        type: 'bar',
        data: {
            labels: labels,
            datasets: [{
                label: '평균 점수',
                data: avgScores,
                backgroundColor: 'rgba(241, 196, 15, 0.8)',
                borderColor: 'rgba(241, 196, 15, 1)',
                borderWidth: 1,
                yAxisID: 'y'
            }, {
                label: '참여 수',
                data: voteCounts,
                type: 'line',
                borderColor: 'rgba(155, 89, 182, 1)',
                backgroundColor: 'rgba(155, 89, 182, 0.1)',
                yAxisID: 'y1'
            }]
        },
        options: {
            responsive: true,
            scales: {
                y: {
                    type: 'linear',
                    display: true,
                    position: 'left',
                    max: 5,
                    min: 0
                },
                y1: {
                    type: 'linear',
                    display: true,
                    position: 'right',
                    grid: {
                        drawOnChartArea: false,
                    },
                }
            }
        }
    });
}

// 상위 참여자 목록 업데이트
function updateTopParticipants(participants) {
    const container = document.getElementById('participants-list');
    
    if (!participants || participants.length === 0) {
        container.innerHTML = '<p>참여자 정보가 없습니다.</p>';
        return;
    }
    
    container.innerHTML = participants.map((participant, index) => `
        <div class="participant-item">
            <div class="participant-rank">${index + 1}</div>
            <div class="participant-info">
                <div class="participant-id">${participant.userId}</div>
                <div class="participant-stats">
                    ${participant.voteCount}표 • ${participant.participationPeriod}
                </div>
            </div>
        </div>
    `).join('');
}