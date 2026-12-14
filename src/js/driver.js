(() => {
  const $ = selector => document.querySelector(selector);
  const levels = ['Level 1', 'Level 2', 'Level 3'];
  class Vehicle {
    get type() { throw new Error('Vehicle subtype must define its type.'); }
    get spaceType() { throw new Error('Vehicle subtype must define its compatible space type.'); }
    getHourlyRate(settings) { throw new Error('Vehicle subtype must define its hourly rate.'); }
    isCompatible(space) { return Boolean(space && space.type === this.spaceType); }
  }
  class FeePolicy {
    calculateFee(vehicle, hours, settings) { throw new Error('FeePolicy subtype must calculate fees.'); }
    calculateOvertimeFee(minutes, settings) { throw new Error('FeePolicy subtype must calculate overtime fees.'); }
  }
  class Rate extends FeePolicy {
    calculateFee(vehicle, hours, settings) {
      return Math.max(1, Number(hours) || 1) * vehicle.getHourlyRate(settings);
    }
    calculateOvertimeFee(minutes, settings) {
      return Math.round(Math.max(0, Number(settings.overtimeMinuteRate) || 0) * Math.max(0, Number(minutes) || 0) * 100) / 100;
    }
  }
  class PaymentProcessor {
    process(amount) { throw new Error('PaymentProcessor subtype must process payments.'); }
  }
  class SimulatedPaymentProcessor extends PaymentProcessor {
    process(amount) {
      const checkedAmount = Number(amount);
      if (!Number.isFinite(checkedAmount) || checkedAmount < 0) throw new Error('Payment amount must be a non-negative number.');
      return true;
    }
  }
  class MayaPaymentProcessor extends SimulatedPaymentProcessor {}
  class PayPalPaymentProcessor extends SimulatedPaymentProcessor {}
  class GCashPaymentProcessor extends SimulatedPaymentProcessor {}
  class GoMoPaymentProcessor extends SimulatedPaymentProcessor {}
  class CashPaymentProcessor extends SimulatedPaymentProcessor {}
  class OtherEWalletPaymentProcessor extends SimulatedPaymentProcessor {}
  class ReservationPolicy {
    canReserve(settings) { throw new Error('ReservationPolicy subtype must decide whether reservations are enabled.'); }
    getExpiresAt(arrivalAt, settings) { throw new Error('ReservationPolicy subtype must calculate reservation expiry.'); }
    isExpired(reservation, now, settings) { throw new Error('ReservationPolicy subtype must determine expiry.'); }
  }
  class DefaultReservationPolicy extends ReservationPolicy {
    canReserve(settings) { return Boolean(settings.reservationsEnabled); }
    graceMinutes(settings) { return Math.max(1, Number(settings.reservationGraceMinutes ?? 30)); }
    getExpiresAt(arrivalAt, settings) {
      const arrivalTime = new Date(arrivalAt).getTime();
      return arrivalTime + this.graceMinutes(settings) * 60000;
    }
    isExpired(reservation, now, settings) {
      const arrivalAt = new Date(reservation.arrivalAt || reservation.createdAt || now).getTime();
      const expiry = reservation.expiresAt
        ? new Date(reservation.expiresAt).getTime()
        : this.getExpiresAt(arrivalAt, settings);
      return now > expiry;
    }
  }
  class ShortGraceReservationPolicy extends DefaultReservationPolicy {
    graceMinutes(settings) { return Math.min(super.graceMinutes(settings), 15); }
  }
  class ExtendedGraceReservationPolicy extends DefaultReservationPolicy {
    graceMinutes(settings) { return super.graceMinutes(settings) * 2; }
  }
  class Car extends Vehicle {
    get type() { return 'Car'; }
    get spaceType() { return 'Car'; }
    getHourlyRate(settings) { return Number(settings.rates.car); }
  }
  class Motorcycle extends Vehicle {
    get type() { return 'Motorcycle'; }
    get spaceType() { return 'Motorcycle'; }
    getHourlyRate(settings) { return Number(settings.rates.motorcycle); }
  }
  class SuvVan extends Vehicle {
    get type() { return 'SUV / Van'; }
    get spaceType() { return 'SUV / Van'; }
    getHourlyRate(settings) { return Number(settings.rates.suvVan); }
  }
  class TruckBus extends Vehicle {
    get type() { return 'Truck / Bus'; }
    get spaceType() { return 'Truck / Bus'; }
    getHourlyRate(settings) { return Number(settings.rates.truckBus); }
  }
  const vehicleTypes = {
    'Car': Car,
    'Motorcycle': Motorcycle,
    'SUV / Van': SuvVan,
    'Truck / Bus': TruckBus
  };
  const vehicleFor = type => {
    const VehicleClass = vehicleTypes[type];
    if (!VehicleClass) throw new Error(`Unsupported vehicle type: ${type}`);
    return new VehicleClass();
  };
  const feePolicy = new Rate();
  const paymentProcessors = {
    'Maya': new MayaPaymentProcessor(),
    'PayPal': new PayPalPaymentProcessor(),
    'GCash': new GCashPaymentProcessor(),
    'GoMo': new GoMoPaymentProcessor(),
    'Cash': new CashPaymentProcessor(),
    'Other e-wallet': new OtherEWalletPaymentProcessor()
  };
  const processPayment = (method, amount) => {
    const processor = paymentProcessors[method];
    if (!processor) throw new Error(`Unsupported payment method: ${method}`);
    return processor.process(amount);
  };
  const reservationPolicies = {
    standard: new DefaultReservationPolicy(),
    shortGrace: new ShortGraceReservationPolicy(),
    extendedGrace: new ExtendedGraceReservationPolicy()
  };
  let reservationPolicy = reservationPolicies.standard;
  const makeDefaultSpaces = () => {
  const spaces = [];
  ['1A','1B','1C','1D','1E','1F','1G','1H','2A','2B','2C','2D','2E','2F','2G','2H','3A','3B','3C','3D','3E','3F','3G','3H'].forEach((id,i)=>spaces.push({id,level:levels[Math.floor(i/8)],type:['Car','Motorcycle','SUV / Van','Truck / Bus'][i%4],status:'Available'}));
  ['1J','1K','1L','1M','1N','1P','1Q','1R','2J','2K','2L','2M','2N','2P','2Q','2R','3J','3K','3L','3M','3N','3P','3Q','3R'].forEach((id,i)=>spaces.push({id,level:levels[Math.floor(i/8)],type:['Car','Motorcycle','SUV / Van','Truck / Bus'][i%4],status:'Occupied'}));
  ['1S','1T','2S','2T','3S'].forEach((id,i)=>spaces.push({id,level:levels[Math.floor(i/2)],type:['Car','SUV / Van','Truck / Bus'][i%3],status:'Reserved'}));
  ['2U','3U','3V'].forEach((id,i)=>spaces.push({id,level:id[0]==='2'?'Level 2':'Level 3',type:['Car','SUV / Van','Truck / Bus'][i%3],status:'Out of service'}));
  return spaces;
  };
  const readState = () => { try { return JSON.parse(localStorage.getItem('parkside-state') || 'null') || {}; } catch { return {}; } };
  let state = readState();
  state.spaces?.forEach(space => { if (space.type === 'Standard') space.type = 'Car'; else if (space.type === 'EV') space.type = 'SUV / Van'; else if (space.type === 'Accessible') space.type = 'Truck / Bus'; });
  [...(state.sessions || []), ...(state.reservations || [])].forEach(record => { if (record.vehicle === 'EV') record.vehicle = 'SUV / Van'; else if (record.vehicle === 'Accessible') record.vehicle = 'Truck / Bus'; });
  state.spaces ||= makeDefaultSpaces();
  state.reservations ||= [];
  state.sessions ||= [];
  state.payments ||= [];
  state.waitingQueue ||= [];
  state.activities ||= [];
  function normalizeCurrencyRecords(data) {
    data.payments.forEach(payment => {
      const amount = Number(String(payment.amount ?? '').replace(/[^\d.-]/g, ''));
      if (Number.isFinite(amount)) payment.amount = `₱${amount.toFixed(2)}`;
    });
    data.activities.forEach(activity => {
      if (typeof activity.text === 'string') activity.text = activity.text.replace(/\$(?=\s*\d)/g, '₱');
    });
  }
  normalizeCurrencyRecords(state);
  const defaultSettings={rates:{car:2.5,motorcycle:1.25,suvVan:3.5,truckBus:4.5},overtimeMinuteRate:0.05,overtimeGraceMinutes:5,maxSessionHours:8,reservationGraceMinutes:30,reservationPolicy:'standard',reservationsEnabled:true,expiryReminders:true};
  const savedRates=state.settings?.rates||{}; state.settings={...defaultSettings,...state.settings,rates:{car:savedRates.car??savedRates.standard??2.5,motorcycle:savedRates.motorcycle??1.25,suvVan:savedRates.suvVan??savedRates.ev??3.5,truckBus:savedRates.truckBus??4.5}};
  if (!reservationPolicies[state.settings.reservationPolicy]) state.settings.reservationPolicy = 'standard';
  reservationPolicy = reservationPolicies[state.settings.reservationPolicy];
  state.reservations.forEach(reservation=>{if(reservation.status==='Reserved'&&!reservation.expiresAt){let arrivalAt=new Date(reservation.arrivalAt||reservation.createdAt||(reservation.arrival&&reservation.arrival!=='Now'?new Date(new Date().toDateString()+' '+reservation.arrival):Date.now()));if(Number.isNaN(arrivalAt.getTime()))arrivalAt=new Date();reservation.arrivalAt=arrivalAt.toISOString();reservation.expiresAt=new Date(reservationPolicy.getExpiresAt(arrivalAt,state.settings)).toISOString();}});
  let levelFilter = 'All';
  let chosenVehicle = $('#vehicleType').value;
  let pendingSpace = null;
  let checkoutSpace = null;
  let paymentReservationReference = null;
  let paymentFailed = false;
  let cashChange = 0;

  function syncCashTenderField() {
    const isCash = $('#driverPaymentMethod').value === 'Cash';
    $('#cashTenderWrap').hidden = !isCash;
    $('#cashTendered').required = isCash;
  }

  const isCompatible = (space, vehicle) => vehicleFor(vehicle).isCompatible(space);
  const availableCount = () => state.spaces.filter(space => space.status === 'Available').length;
  const rateFor = vehicle => vehicleFor(vehicle).getHourlyRate(state.settings);
  const prepaidHoursFor = reservation => {
  if(reservation.endAt&&reservation.arrivalAt){const hours=(new Date(reservation.endAt)-new Date(reservation.arrivalAt))/3600000;return Math.max(1,Math.ceil(hours));}
  return reservation.duration==='All day'?Number(state.settings.maxSessionHours):Math.max(1,Number.parseInt(reservation.duration,10)||1);
  };
  const prepaidAmountFor = reservation => feePolicy.calculateFee(vehicleFor(reservation.vehicle),prepaidHoursFor(reservation),state.settings);
  const arrivalOffset = choice => {const minutes=choice.match(/^In (\d+) minutes?$/);if(minutes)return Number(minutes[1])*60000;if(choice==='In 1 hour')return 60*60000;if(choice==='In 2 hours')return 120*60000;return 0;};
  const fmtMoney = amount => '₱' + amount.toFixed(2);
  const elapsedMs = session => Math.max(0, Date.now() - new Date(session.startedAt || Date.now()).getTime());
  const elapsedLabel = ms => { const mins=Math.floor(ms/60000),hours=Math.floor(mins/60);return hours?`${hours}h ${mins%60}m`:`${mins}m`; };
  const reservationForSession = session => state.reservations.find(item=>item.reference===session.reservationReference);
  const reservedOvertimeMinutes = (reservation,now=Date.now()) => reservation?.endAt?Math.max(0,Math.ceil((now-(new Date(reservation.endAt).getTime()+Math.max(0,Number(state.settings.overtimeGraceMinutes)||0)*60000))/60000)):0;
  const overtimeChargeFor = (reservation,minutes) => feePolicy.calculateOvertimeFee(minutes,state.settings);
  const feeFor = session => {
  const reservation=reservationForSession(session);
  if(reservation?.endAt){const reservedPrice=Number(String(reservation.paidAmount||'0').replace(/[^\d.-]/g,''));return reservedPrice+overtimeChargeFor(reservation,reservedOvertimeMinutes(reservation));}
  const hours=Math.max(1,Math.ceil(elapsedMs(session)/3600000)),limit=Math.max(1,Number(state.settings.maxSessionHours)||8);
  return feePolicy.calculateFee(vehicleFor(session.vehicle),hours+Math.max(0,hours-limit),state.settings);
  };
  const save = () => { try { localStorage.setItem('parkside-state', JSON.stringify(state)); } catch {} };
  function processWaitingQueue() {
    state.waitingQueue ||= [];
    const now = Date.now();
    state.waitingQueue.filter(item => item.status === 'Offered' && (!Number.isFinite(new Date(item.offeredAt).getTime()) || now - new Date(item.offeredAt).getTime() >= 5 * 60000))
      .forEach(item => {
        const space = state.spaces.find(candidate => candidate.id === item.assignedSpace);
        if (space?.status === 'Reserved') space.status = 'Available';
        item.status = 'Cancelled'; item.expiredAt = new Date(now).toISOString();
        if (state.driverProfile?.queueRequestId === item.id) delete state.driverProfile.queueRequestId;
        state.activities.unshift({icon:'cal',text:`FIFO space offer for ${item.driver} expired; the space returned to availability`,time:'Just now'});
      });
    const waiting = state.waitingQueue.filter(item => item.status === 'Waiting')
      .sort((a,b) => new Date(a.queuedAt).getTime() - new Date(b.queuedAt).getTime());
    state.spaces.filter(space => space.status === 'Available').forEach(space => {
      const next = waiting.find(item => !item.assignedSpace && isCompatible(space, item.vehicle));
      if (!next) return;
      space.status = 'Reserved'; next.status = 'Offered'; next.assignedSpace = space.id;
      next.offeredAt = new Date().toISOString(); waiting.splice(waiting.indexOf(next), 1);
      state.activities.unshift({icon:'cal',text:`FIFO queue offered space ${space.id} to ${next.driver}`,time:'Just now'});
    });
  }
  function renderQueueStatus() {
    const node = $('#queueStatus'), request = state.waitingQueue.find(item => item.id === state.driverProfile?.queueRequestId);
    node.replaceChildren(); if (!request) return;
    if (request.status === 'Cancelled') { delete state.driverProfile.queueRequestId; return; }
    const ordered = state.waitingQueue.filter(item => item.status === 'Waiting').sort((a,b) => new Date(a.queuedAt)-new Date(b.queuedAt));
    const label = document.createElement('p');
    label.textContent = request.status === 'Offered' ? `Compatible space ${request.assignedSpace} is ready for ${request.driver}.` : `You are number ${ordered.findIndex(item => item.id === request.id)+1} in the FIFO queue.`;
    node.append(label);
    if (request.status === 'Offered') { const accept=document.createElement('button');accept.type='button';accept.textContent='Accept offered space';accept.onclick=()=>acceptQueueOffer(request);node.append(accept); }
    const cancel=document.createElement('button');cancel.type='button';cancel.textContent='Leave queue';cancel.onclick=()=>cancelQueueRequest(request);node.append(cancel);
  }
  function cancelQueueRequest(request) {
    if (request.assignedSpace) { const space=state.spaces.find(item=>item.id===request.assignedSpace);if(space?.status==='Reserved')space.status='Available'; }
    state.waitingQueue=state.waitingQueue.filter(item=>item.id!==request.id);
    if(state.driverProfile?.queueRequestId===request.id)delete state.driverProfile.queueRequestId;
    processWaitingQueue();save();render();
  }
  function acceptQueueOffer(request) {
    if (!reservationPolicy.canReserve(state.settings)) { showToast('Reservations are currently disabled.'); return; }
    processWaitingQueue();
    if (request.status !== 'Offered') { save(); render(); showToast('That queue offer expired.'); return; }
    const space=state.spaces.find(item=>item.id===request.assignedSpace);
    if(request.status!=='Offered'||!space||space.status!=='Reserved'||!isCompatible(space,request.vehicle)){
      if(space?.status==='Reserved')space.status='Available';request.status='Waiting';delete request.assignedSpace;processWaitingQueue();save();render();showToast('That offer is no longer available. Your place remains in the queue.');return;
    }
    const createdAt=Date.now(),arrivalAt=createdAt,reference='PS-'+Math.random().toString(36).slice(2,7).toUpperCase();
    const durationHours=Math.max(1,Number(state.settings.maxSessionHours)||8),duration=`${durationHours} hours`;
    const reservation={driver:request.driver,plate:request.plate,vehicle:request.vehicle,space:space.id,arrival:'Now',duration,endAt:new Date(arrivalAt+durationHours*3600000).toISOString(),status:'Reserved',reference,createdAt:new Date(createdAt).toISOString(),arrivalAt:new Date(arrivalAt).toISOString(),expiresAt:new Date(reservationPolicy.getExpiresAt(arrivalAt,state.settings)).toISOString(),paymentStatus:'Pending',queueRequestId:request.id};
    state.reservations.unshift(reservation);state.waitingQueue=state.waitingQueue.filter(item=>item.id!==request.id);state.driverProfile={name:request.driver,plate:request.plate,reference};
    state.activities.unshift({icon:'cal',text:`<strong>${request.driver}</strong> accepted FIFO queue offer for space ${space.id}`,time:'Just now'});save();render();showToast(`Space ${space.id} is reserved. Complete payment before parking.`);
  }
  function checkTimeReminder(){
  state.sessions.forEach(session=>{
  const reservation=reservationForSession(session),limitAt=reservation?.endAt?new Date(reservation.endAt).getTime():new Date(session.startedAt||Date.now()).getTime()+Math.max(1,Number(state.settings.maxSessionHours)||8)*3600000;
  if(state.settings.expiryReminders&&!session.reminderSent&&Date.now()>=limitAt-30*60000){
  session.reminderSent=true;
  state.activities.unshift({icon:'alert',text:`<strong>${session.driver}</strong> is 30 minutes from the parking time limit`,time:'Just now'});
  save();
  if(state.driverProfile?.plate===session.plate)showToast('Parking time limit reminder: 30 minutes remaining.');
  }
  });
  }
  function expireReservations(){let changed=false;state.reservations.forEach(reservation=>{if(reservation.status==='Reserved'&&reservationPolicy.isExpired(reservation,Date.now(),state.settings)){reservation.status='Cancelled';reservation.cancellationReason='No-show after arrival grace period';reservation.cancelledAt=new Date().toISOString();const space=state.spaces.find(item=>item.id===reservation.space);if(space?.status==='Reserved')space.status='Available';state.incidents||=[];state.incidents.unshift({id:'INC-'+Date.now()+'-'+reservation.space,type:'Reservation cancelled after no-show',details:`Reservation ${reservation.reference} was automatically cancelled after its arrival grace period expired.`,space:reservation.space,status:'Open',createdAt:new Date().toISOString()});state.activities.unshift({icon:'cal',text:`<strong>${reservation.driver}</strong>'s reservation ${reservation.reference} was cancelled after the arrival grace period`,time:'Just now'});changed=true;}});if(changed){processWaitingQueue();save();render();}}
  function cancelReservation(reference){const reservation=state.reservations.find(item=>item.reference===reference);if(!reservation||reservation.status!=='Reserved')return;reservation.status='Cancelled';reservation.cancelledAt=new Date().toISOString();const space=state.spaces.find(item=>item.id===reservation.space);if(space?.status==='Reserved')space.status='Available';processWaitingQueue();state.activities.unshift({icon:'cal',text:`<strong>${reservation.driver}</strong> cancelled reservation ${reservation.reference}`,time:'Just now'});save();render();showToast('Reservation cancelled. The space is available again.');}

  function renderSpaces() {
  const matches=state.spaces.filter(space=>space.status==='Available'&&isCompatible(space,chosenVehicle)).filter(space=>levelFilter==='All'||space.level===levelFilter);
  $('#heroAvailable').textContent=availableCount();
  $('#resultCount').textContent=matches.length;
  $('#baseRate').textContent=`${fmtMoney(rateFor(chosenVehicle))} / hour`;
  $('#driverSpaceGrid').innerHTML=matches.map(space=>{
  const price=rateFor(chosenVehicle);
  const kind=space.type;
  return `<article class="driver-space-card"><div class="driver-space-top"><span class="driver-space-type">${kind}</span><span class="driver-open-pill"><i></i>Available</span></div><div class="driver-space-id">${space.id}</div><div class="driver-space-location">${space.level} <span>  </span> Near ${space.level==='Level 1'?'main entrance':space.level==='Level 2'?'elevator':'north exit'}</div><div class="driver-space-bottom"><span class="driver-space-price">${fmtMoney(price)}<small> / hour</small></span><button class="reserve-space-btn" data-space="${space.id}">Reserve this spot <span>  </span></button></div></article>`;
  }).join('');
  $('#noSpaces').hidden=matches.length>0;
  $('#driverSpaceGrid').hidden=matches.length===0;
  document.querySelectorAll('[data-space]').forEach(button=>button.addEventListener('click',()=>openReserve(button.dataset.space)));
  }
  function renderVisit(){
  const profile=state.driverProfile;
  if(!profile){$('#myVisit').hidden=true;$('#driverPaymentHistory').hidden=true;return;}
  const session=state.sessions.find(item=>item.driver===profile.name&&item.plate===profile.plate);
  const reservation=state.reservations.find(item=>item.reference===profile.reference);
  $('#myVisit').hidden=false;
  if(session){
  $('#visitHeading').textContent=`Your car is parked in ${session.space}`;
  $('#visitDescription').textContent=`${profile.plate} - ${session.vehicle} - ${session.reminderSent?'30 minute time-limit reminder sent':`Time limit: ${reservationForSession(session)?.duration||state.settings.maxSessionHours+' hours'}`}`;
  $('#visitDuration').textContent=elapsedLabel(elapsedMs(session));$('#visitFee').textContent=fmtMoney(feeFor(session));
  $('#driverCheckout').hidden=false;$('#driverCheckout').textContent='End parking';$('#driverCheckout').onclick=()=>endParking(session.space);$('#cancelMyReservation').hidden=true;
  }else if(reservation?.status==='Reserved'){
  $('#visitHeading').textContent=`Space ${reservation.space} is saved for you`;$('#visitDescription').textContent=`${reservation.arrival} - ${reservation.duration} - ${reservation.plate}`;
  $('#visitDuration').textContent=reservation.paymentStatus==='Paid'?'Starts '+new Date(reservation.arrivalAt).toLocaleTimeString([], {hour:'numeric',minute:'2-digit'}):'Payment required before parking';$('#visitFee').textContent=reservation.paymentStatus==='Paid'?'Prepaid '+reservation.paidAmount:'Pay '+fmtMoney(prepaidAmountFor(reservation));$('#driverCheckout').hidden=false;$('#driverCheckout').textContent=reservation.paymentStatus==='Paid'?'I have arrived - start parking':'Pay before parking';$('#driverCheckout').onclick=()=>reservation.paymentStatus==='Paid'?checkInReservation(reservation):openReservationPayment(reservation);
  $('#cancelMyReservation').hidden=false;$('#cancelMyReservation').onclick=()=>cancelReservation(reservation.reference);
  }else if(reservation&&['Expired','Cancelled'].includes(reservation.status)){
  $('#visitHeading').textContent=reservation.status==='Expired'?'Your reservation expired':'Reservation cancelled';$('#visitDescription').textContent=reservation.cancellationReason==='No-show after arrival grace period'?'The arrival grace period ended without check-in. This space is available again.':'This space is available again. Search for a new reservation whenever you are ready.';
  $('#visitDuration').textContent='Not started';$('#visitFee').textContent='-';$('#driverCheckout').hidden=true;$('#cancelMyReservation').hidden=true;
  }else if(state.lastReceipt?.driver===profile.name&&state.lastReceipt?.plate===profile.plate){
  $('#visitHeading').textContent='Thanks for parking with us';$('#visitDescription').textContent=`Payment complete - Receipt ${state.lastReceipt.receipt}`;
  $('#visitDuration').textContent=state.lastReceipt.duration;$('#visitFee').textContent=state.lastReceipt.amount;$('#driverCheckout').hidden=true;$('#cancelMyReservation').hidden=true;
  }else{$('#myVisit').hidden=true;$('#cancelMyReservation').hidden=true;}
  const receipts=state.payments.filter(payment=>payment.driver===profile.name||payment.plate===profile.plate).slice(0,5);
  $('#driverPaymentHistory').hidden=receipts.length===0;
  $('#driverReceiptList').innerHTML=receipts.map(payment=>`<div class="driver-receipt-row"><span>${payment.receipt} - ${payment.method} - ${payment.duration}${payment.method==='Cash'&&payment.change?` - Change ${payment.change}`:''}</span><strong>${payment.amount}</strong></div>`).join('');
  }  function render(){renderSpaces();renderVisit();renderQueueStatus();}
  function openReserve(spaceId){
  if(!reservationPolicy.canReserve(state.settings)){showToast('Reservations are currently disabled.');return;}
  const space=state.spaces.find(item=>item.id===spaceId);
  if(!space||space.status!=='Available'||!isCompatible(space,chosenVehicle)){showToast('That spot is no longer available. Choose another.');render();return;}
  pendingSpace=space.id;
  $('#reservationArrival').value=$('#arrivalTime').value;
  $('#ticketSpace').textContent=space.id;
  $('#ticketArrival').textContent=$('#reservationArrival').value;
  $('#ticketVehicle').textContent=chosenVehicle;
  $('#reserveDetails').hidden=false;$('#ticketArea').hidden=true;$('#driverCheckin').hidden=true;
  $('#reserveKicker').textContent='READY WHEN YOU ARE';$('#reserveTitle').textContent='Confirm your reservation';
  const overtimePerMinute=Math.max(0,Number(state.settings.overtimeMinuteRate)||0);
  $('#reserveCopy').textContent=`Add your details to reserve space ${space.id} for ${$('#reservationArrival').value.toLowerCase()}. Pay before parking starts. A ${state.settings.overtimeGraceMinutes}-minute grace period applies after your reserved time; overtime then costs ${fmtMoney(overtimePerMinute)} per minute.`;
  $('#doneReserve').textContent='Confirm reservation';
  $('#reserveModal').classList.add('open');$('#reserveModal').setAttribute('aria-hidden','false');$('#driverName').focus();
  }
  function confirmReservation(){
  const space=state.spaces.find(item=>item.id===pendingSpace);
  if(!space||space.status!=='Available'||!isCompatible(space,chosenVehicle)){showToast('That spot is no longer available. Choose another.');closeReserve();render();return;}
  const nameInput=$('#driverName'),plateInput=$('#driverPlate');
  const driver=nameInput.value.trim(),plate=plateInput.value.trim().toUpperCase();
  if(!driver){nameInput.focus();showToast('Please enter your name to reserve a parking spot.');return;}
  if(!plate){plateInput.focus();showToast('Please enter your license plate to reserve a parking spot.');return;}
  const reference='PS-'+Math.random().toString(36).slice(2,7).toUpperCase();
  space.status='Reserved';
  const createdAt=Date.now(),arrivalChoice=$('#reservationArrival').value;$('#arrivalTime').value=arrivalChoice;const arrivalAt=createdAt+arrivalOffset(arrivalChoice),selectedDuration=$('#stayDuration').value;
  const durationHours=selectedDuration==='All day'?Math.max(1,Number(state.settings.maxSessionHours)||8):Math.max(1,Number.parseInt(selectedDuration,10)||1),durationLabel=selectedDuration,endAt=arrivalAt+durationHours*3600000;
  state.reservations.unshift({driver,plate,vehicle:chosenVehicle,space:space.id,arrival:arrivalChoice,duration:durationLabel,endAt:new Date(endAt).toISOString(),status:'Reserved',reference,createdAt:new Date(createdAt).toISOString(),arrivalAt:new Date(arrivalAt).toISOString(),expiresAt:new Date(reservationPolicy.getExpiresAt(arrivalAt,state.settings)).toISOString()});
  const reservation=state.reservations[0];reservation.paymentStatus='Pending';
  state.driverProfile={name:driver,plate,reference};
  state.activities.unshift({icon:'cal',text:`<strong>${driver}</strong> reserved space ${space.id}`,time:'Just now'});
  save();pendingSpace=null;paymentReservationReference=reference;paymentFailed=false;
  const prepaidHours=durationHours;
  const prepaidAmount=feePolicy.calculateFee(vehicleFor(chosenVehicle),prepaidHours,state.settings);
  $('#driverPaymentTitle').textContent='Pay before parking';$('#driverPaymentSummary').textContent=`Reservation ${reference} at space ${space.id}  ${selectedDuration} prepaid  amount due ${fmtMoney(prepaidAmount)}. Payment is required before your parking session can start.`;
  $('#driverPaymentError').hidden=true;$('#completeDriverPayment').textContent='Pay and reserve';$('#driverPaymentModal').classList.add('open');$('#driverPaymentModal').setAttribute('aria-hidden','false');
  $('#reserveModal').classList.remove('open');$('#reserveModal').setAttribute('aria-hidden','true');
  }
  function activateDueReservations(){
  let changed=false;const now=Date.now();
  state.reservations.filter(item=>item.status==='Reserved'&&item.paymentStatus==='Paid'&&new Date(item.arrivalAt).getTime()<=now).forEach(current=>{
  if(current.expiresAt&&new Date(current.expiresAt).getTime()<now)return;
  const space=state.spaces.find(item=>item.id===current.space);
  if(!space||space.status!=='Reserved'||!isCompatible(space,current.vehicle))return;
  current.status='Checked in';current.checkedInAt=new Date(Math.max(now,new Date(current.arrivalAt).getTime())).toISOString();space.status='Occupied';
  state.sessions.unshift({driver:current.driver,plate:current.plate,vehicle:current.vehicle,space:current.space,started:'Just now',startedAt:current.checkedInAt,duration:'0m',status:'Active',reservationReference:current.reference});
  state.activities.unshift({icon:'car',text:`<strong>${current.driver}</strong> arrived for reserved space ${space.id}; parking started`,time:'Just now'});changed=true;
  });if(changed)save();
  }
  function checkInReservation(reservation){
  const current=state.reservations.find(item=>item.reference===reservation.reference);
  if(current?.status==='Checked in'){showToast('Parking has already started for this reservation.');return;}
  if(current?.paymentStatus!=='Paid'){showToast('Payment is required before parking can start.');openReservationPayment(current);return;}
  if(!current||current.status!=='Reserved'||reservationPolicy.isExpired(current,Date.now(),state.settings)){expireReservations();showToast('This reservation has expired or is no longer active.');return;}
  if(current.arrivalAt&&Date.now()<new Date(current.arrivalAt).getTime()){showToast('Your reservation arrival window has not started yet.');return;}
  const space=state.spaces.find(item=>item.id===reservation.space);
  if(!current||current.status!=='Reserved'||!space||space.status!=='Reserved'||!isCompatible(space,current.vehicle)){
  state.incidents||=[];state.incidents.unshift({id:'INC-'+Date.now(),type:'Reservation exception',details:`Reservation ${reservation.reference} could not be verified against space ${reservation.space}.`,space:reservation.space,status:'Open',createdAt:new Date().toISOString()});
  state.alertOpen=true;save();showToast('Reservation could not be verified. An administrator has been notified.');return;
  }
  current.status='Checked in';current.checkedInAt=new Date().toISOString();space.status='Occupied';
  state.sessions.unshift({driver:current.driver,plate:current.plate,vehicle:current.vehicle,space:current.space,started:'Just now',startedAt:current.checkedInAt,duration:'0m',status:'Active',reservationReference:current.reference});
  state.activities.unshift({icon:'car',text:`<strong>${current.driver}</strong> checked in at space ${space.id}`,time:'Just now'});
  save();$('#reserveModal').classList.remove('open');$('#reserveModal').setAttribute('aria-hidden','true');render();showToast(`Reservation verified. Session started at ${space.id}.`);
  }
  function openPayment(spaceId){
  const session=state.sessions.find(item=>item.space===spaceId);if(!session)return;
  checkoutSpace=spaceId;paymentFailed=false;
  paymentReservationReference=null;$('#driverPaymentTitle').textContent='Review your parking fee';
  $('#driverPaymentSummary').textContent=`${elapsedLabel(elapsedMs(session))} parked  ${session.space}  amount due ${fmtMoney(feeFor(session))}`;
  $('#driverPaymentError').hidden=true;$('#completeDriverPayment').textContent='Pay now';
  cashChange=0;$('#cashTendered').value='';syncCashTenderField();$('#driverPaymentModal').classList.add('open');$('#driverPaymentModal').setAttribute('aria-hidden','false');
  }
  function openReservationPayment(reservation){paymentReservationReference=reservation.reference;paymentFailed=false;cashChange=0;$('#cashTendered').value='';syncCashTenderField();$('#driverPaymentTitle').textContent='Pay before parking';$('#driverPaymentSummary').textContent=`Reservation ${reservation.reference} at space ${reservation.space}  ${reservation.duration} prepaid  amount due ${fmtMoney(prepaidAmountFor(reservation))}. Payment is required before parking starts.`;$('#driverPaymentError').hidden=true;$('#completeDriverPayment').textContent='Pay and reserve';$('#driverPaymentModal').classList.add('open');$('#driverPaymentModal').setAttribute('aria-hidden','false');}
  function simulateFailure(){paymentFailed=true;const session=state.sessions.find(item=>item.space===checkoutSpace);if(session&&!session.paymentIncidentId){state.incidents||=[];session.paymentIncidentId='INC-'+Date.now();state.incidents.unshift({id:session.paymentIncidentId,type:'Failed payment',details:`Payment attempt for ${session.driver} was declined. The active session remains open.`,space:session.space,status:'Open',createdAt:new Date().toISOString()});save();}$('#driverPaymentError').textContent=paymentReservationReference?'Payment was declined. Your reservation is held, but parking will not start until payment succeeds. Choose retry to try again.':'Payment was declined. Your session remains active and your space stays occupied. Choose retry to try again.';$('#driverPaymentError').hidden=false;$('#completeDriverPayment').textContent='Retry payment';}
  function paymentAmountDue(){
  if(paymentReservationReference){const reservation=state.reservations.find(item=>item.reference===paymentReservationReference);return reservation?prepaidAmountFor(reservation):0;}
  const session=state.sessions.find(item=>item.space===checkoutSpace);if(!session)return 0;
  const amount=feeFor(session);
  if($('#driverPaymentTitle').textContent==='Pay overtime charge'){
    const paid=Number(String(state.reservations.find(item=>item.reference===session.reservationReference)?.paidAmount||'0').replace(/[^\d.-]/g,''));
    return Math.max(0,amount-paid);
  }
  return amount;
  }
  function completePayment(){
  const method=$('#driverPaymentMethod').value;
  const amountDue=paymentAmountDue();
  cashChange=0;
  if(method==='Cash'){
    const tendered=Number($('#cashTendered').value);
    if($('#cashTendered').value.trim()===''||!Number.isFinite(tendered)||tendered<0){$('#driverPaymentError').textContent='Enter a valid cash amount.';$('#driverPaymentError').hidden=false;return;}
    if(tendered<amountDue){$('#driverPaymentError').textContent=`Payment declined. You entered ${fmtMoney(tendered)}, but ${fmtMoney(amountDue)} is due. Please enter enough cash.`;$('#driverPaymentError').hidden=false;$('#completeDriverPayment').textContent=paymentReservationReference?'Retry payment':'Retry payment';return;}
    cashChange=Math.round((tendered-amountDue)*100)/100;
  }
  if(!processPayment(method,amountDue)){simulateFailure();return;}
  if(paymentFailed){paymentFailed=false;$('#driverPaymentError').textContent='Retry successful. Your payment has been recorded.';$('#driverPaymentError').hidden=false;setTimeout(()=>paymentReservationReference?finishReservationPayment():finishCheckout(),550);return;}
  paymentReservationReference?finishReservationPayment():finishCheckout();
  }
  function finishReservationPayment(){
  const reservation=state.reservations.find(item=>item.reference===paymentReservationReference);if(!reservation)return;
  const amount=prepaidAmountFor(reservation),receipt='RCP-'+(20482+state.payments.length),payment={receipt,driver:reservation.driver,space:reservation.space,duration:reservation.duration,method:$('#driverPaymentMethod').value,amount:fmtMoney(amount),status:'Paid',paidAt:new Date().toISOString(),plate:reservation.plate,...($('#driverPaymentMethod').value==='Cash'?{cashTendered:$('#cashTendered').value,change:fmtMoney(cashChange)}:{})};
  reservation.paymentStatus='Paid';reservation.paidAmount=payment.amount;reservation.paymentReceipt=receipt;state.payments.unshift(payment);state.lastReceipt={...payment};state.activities.unshift({icon:'pay',text:`<strong>${reservation.driver}</strong> prepaid ${payment.amount} for reservation ${reservation.reference}`,time:'Just now'});
  save();paymentReservationReference=null;$('#driverPaymentModal').classList.remove('open');$('#driverPaymentModal').setAttribute('aria-hidden','true');
  $('#ticketRef').textContent=reservation.reference;$('#ticketArrival').textContent=reservation.arrival;$('#ticketVehicle').textContent=reservation.vehicle;$('#reserveDetails').hidden=true;$('#ticketArea').hidden=false;
  $('#reserveKicker').textContent='PAYMENT COMPLETE';$('#reserveTitle').textContent='Your spot is reserved';$('#reserveCopy').textContent=`Payment is complete. Parking will start automatically at ${reservation.arrival}. Your reserved stay is ${reservation.duration}, followed by a ${state.settings.overtimeGraceMinutes}-minute grace period before overtime charges begin.`;
  $('#doneReserve').textContent='Got it';$('#driverCheckin').hidden=false;$('#reserveModal').classList.add('open');$('#reserveModal').setAttribute('aria-hidden','false');activateDueReservations();render();showToast(`Payment complete. Receipt ${receipt} issued.${payment.method==='Cash'?` Change: ${fmtMoney(cashChange)}.`:''}`);
  }
  function endParking(spaceId){const index=state.sessions.findIndex(item=>item.space===spaceId);if(index<0)return;const session=state.sessions[index],reservation=reservationForSession(session),minutes=reservedOvertimeMinutes(reservation),extra=reservation?.endAt?overtimeChargeFor(reservation,minutes):0;if(extra>0){checkoutSpace=spaceId;paymentReservationReference=null;paymentFailed=false;cashChange=0;$('#cashTendered').value='';syncCashTenderField();$('#driverPaymentTitle').textContent='Pay overtime charge';$('#driverPaymentSummary').textContent=`You stayed ${minutes} minutes beyond your reserved end time. Overtime is charged at ${fmtMoney(state.settings.overtimeMinuteRate||0)} per minute. Amount due: ${fmtMoney(extra)}.`;$('#driverPaymentError').hidden=true;$('#completeDriverPayment').textContent='Pay overtime';$('#driverPaymentModal').classList.add('open');$('#driverPaymentModal').setAttribute('aria-hidden','false');return;}completeSessionExit(session,0);}
  function completeSessionExit(session,extra){
  const index=state.sessions.indexOf(session);if(index<0)return;const duration=elapsedLabel(elapsedMs(session));
  if(extra>0){const receipt='RCP-'+(20482+state.payments.length),payment={receipt,driver:session.driver,plate:session.plate,space:session.space,duration:'Overtime',method:$('#driverPaymentMethod').value,amount:fmtMoney(extra),status:'Paid',paidAt:new Date().toISOString(),...($('#driverPaymentMethod').value==='Cash'?{cashTendered:$('#cashTendered').value,change:fmtMoney(cashChange)}:{})};state.payments.unshift(payment);state.lastReceipt={...payment};}
  const endedAt=new Date(),reservation=state.reservations.find(item=>item.reference===session.reservationReference),overtimeMinutes=reservedOvertimeMinutes(reservation,endedAt.getTime());
  if(reservation){reservation.status='Completed';reservation.endedAt=endedAt.toISOString();reservation.overtime=overtimeMinutes>0;reservation.overtimeMinutes=overtimeMinutes;reservation.overtimeCharge=fmtMoney(extra);}
  state.sessions.splice(index,1);const space=state.spaces.find(item=>item.id===session.space);if(space)space.status='Available';processWaitingQueue();save();checkoutSpace=null;$('#driverPaymentModal').classList.remove('open');$('#driverPaymentModal').setAttribute('aria-hidden','true');render();showToast(overtimeMinutes>0?'Overtime recorded. Parking ended.':extra>0?'Overtime paid. Parking ended.':'Parking ended.');
  }
  function finishCheckout(){
  if(checkoutSpace&&paymentReservationReference===null&&$('#driverPaymentTitle').textContent==='Pay overtime charge'){const session=state.sessions.find(item=>item.space===checkoutSpace);if(session)completeSessionExit(session,Math.max(0,feeFor(session)-Number(String(state.reservations.find(item=>item.reference===session.reservationReference)?.paidAmount||'0').replace(/[^\d.-]/g,''))));return;}
  const index=state.sessions.findIndex(item=>item.space===checkoutSpace);if(index<0)return;
  const session=state.sessions[index],amount=feeFor(session),duration=elapsedLabel(elapsedMs(session));
  const receipt='RCP-'+(20482+state.payments.length);
  const payment={receipt,driver:session.driver,space:session.space,duration,method:$('#driverPaymentMethod').value,amount:fmtMoney(amount),status:'Paid',paidAt:new Date().toISOString(),...($('#driverPaymentMethod').value==='Cash'?{cashTendered:$('#cashTendered').value,change:fmtMoney(cashChange)}:{})};
  state.payments.unshift(payment);state.sessions.splice(index,1);
  if(session.paymentIncidentId){const incident=state.incidents?.find(item=>item.id===session.paymentIncidentId);if(incident){incident.status='Resolved';incident.resolution='Payment succeeded after retry.';incident.resolvedAt=new Date().toISOString();}}
  const space=state.spaces.find(item=>item.id===session.space);if(space)space.status='Available';processWaitingQueue();
  const reservation=state.reservations.find(item=>item.reference===session.reservationReference);if(reservation)reservation.status='Completed';
  state.lastReceipt={...payment,plate:session.plate};
  state.activities.unshift({icon:'pay',text:`<strong>${session.driver}</strong> paid ${payment.amount} via ${payment.method}  ${receipt}`,time:'Just now'});
  save();checkoutSpace=null;$('#driverPaymentModal').classList.remove('open');$('#driverPaymentModal').setAttribute('aria-hidden','true');render();showToast(`Payment complete. Receipt ${receipt} issued.${payment.method==='Cash'?` Change: ${fmtMoney(cashChange)}.`:''}`);
  }
  function showToast(message){const node=$('#driverToast');node.textContent=message;node.classList.add('show');clearTimeout(window.driverToastTimer);window.driverToastTimer=setTimeout(()=>node.classList.remove('show'),3000);}
  function closeReserve(){pendingSpace=null;$('#reserveModal').classList.remove('open');$('#reserveModal').setAttribute('aria-hidden','true');}
  function closePayment(){checkoutSpace=null;$('#driverPaymentModal').classList.remove('open');$('#driverPaymentModal').setAttribute('aria-hidden','true');}

  $('#findForm').addEventListener('submit',event=>{event.preventDefault();chosenVehicle=$('#vehicleType').value;renderSpaces();$('#results').scrollIntoView({behavior:'smooth',block:'start'});});
  $('#queueJoinForm').addEventListener('submit',event=>{
    event.preventDefault();
    if(!reservationPolicy.canReserve(state.settings)){showToast('Reservations are currently disabled.');return;}
    const driver=$('#queueDriverName').value.trim(),plate=$('#queueDriverPlate').value.trim().toUpperCase();
    if(!driver||!plate)return;
    if(state.waitingQueue.some(item=>item.status!=='Cancelled'&&item.plate===plate)){showToast('This vehicle already has an active queue request.');return;}
    const request={id:'Q-'+Math.random().toString(36).slice(2,9).toUpperCase(),driver,plate,vehicle:chosenVehicle,status:'Waiting',queuedAt:new Date().toISOString()};
    state.waitingQueue.push(request);state.driverProfile={name:driver,plate,queueRequestId:request.id};
    processWaitingQueue();save();render();showToast(request.status==='Offered'?`A compatible space is ready at ${request.assignedSpace}.`:'You joined the FIFO waiting queue.');
  });
  $('#reservationArrival').addEventListener('change',()=>{$('#arrivalTime').value=$('#reservationArrival').value;$('#ticketArrival').textContent=$('#reservationArrival').value;if(pendingSpace){const overtimePerMinute=Math.max(0,Number(state.settings.overtimeMinuteRate)||0);$('#reserveCopy').textContent=`Add your details to reserve space ${pendingSpace} for ${$('#reservationArrival').value.toLowerCase()}. Pay before parking starts. A ${state.settings.overtimeGraceMinutes}-minute grace period applies after your reserved time; overtime then costs ${fmtMoney(overtimePerMinute)} per minute.`;}});
  $('#vehicleType').addEventListener('change',()=>{chosenVehicle=$('#vehicleType').value;renderSpaces();});
  document.querySelectorAll('[data-filter-level]').forEach(button=>button.addEventListener('click',()=>{document.querySelectorAll('[data-filter-level]').forEach(item=>item.classList.toggle('selected',item===button));levelFilter=button.dataset.filterLevel;renderSpaces();}));
  $('#resetFilters').addEventListener('click',()=>{levelFilter='All';document.querySelectorAll('[data-filter-level]').forEach(button=>button.classList.toggle('selected',button.dataset.filterLevel==='All'));renderSpaces();});
  $('#refreshAvailability').addEventListener('click',()=>{state={...state,...readState()};state.spaces||=makeDefaultSpaces();state.reservations||=[];state.sessions||=[];state.payments||=[];state.activities||=[];state.waitingQueue||=[];processWaitingQueue();normalizeCurrencyRecords(state);save();render();showToast('Compatible space availability refreshed.');});
  $('#doneReserve').addEventListener('click',()=>pendingSpace?confirmReservation():closeReserve());
  $('#driverCheckin').addEventListener('click',()=>{const reservation=state.reservations.find(item=>item.reference===state.driverProfile?.reference);if(reservation)checkInReservation(reservation);});
  $('#completeDriverPayment').addEventListener('click',completePayment);$('#simulatePaymentFailure').addEventListener('click',simulateFailure);$('#driverPaymentMethod').addEventListener('change',syncCashTenderField);
  $('#driverPaymentClose').addEventListener('click',closePayment);$('#driverPaymentModal').addEventListener('click',event=>{if(event.target===$('#driverPaymentModal'))closePayment();});
  $('#reserveClose').addEventListener('click',closeReserve);$('#reserveModal').addEventListener('click',event=>{if(event.target===$('#reserveModal'))closeReserve();});
  document.addEventListener('keydown',event=>{if(event.key==='Escape'){closeReserve();closePayment();}});
  window.addEventListener('storage',event=>{if(event.key!=='parkside-state'||!event.newValue)return;try{state=JSON.parse(event.newValue);state.spaces||=makeDefaultSpaces();state.reservations||=[];state.sessions||=[];state.payments||=[];state.activities||=[];state.waitingQueue||=[];processWaitingQueue();normalizeCurrencyRecords(state);save();render();}catch{}});
  save();
  render();
  setInterval(()=>{processWaitingQueue();activateDueReservations();expireReservations();checkTimeReminder();save();if(state.driverProfile)render();},30000);
})();
